package com.shk.myhealth.service;

import java.util.Collection;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.orm.ObjectOptimisticLockingFailureException;

import com.shk.myhealth.dto.request.DayAnswersRequest;
import com.shk.myhealth.entity.DayEntry;
import com.shk.myhealth.entity.RecordStatus;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;

/** The rules of the user's answers, the same for the foods and the exercises of a day. */
final class DayAnswers {

	private DayAnswers() {
	}

	/** Opening a day isn't recording it: it needs some answer. What the user adds is always confirmed. */
	static boolean isRecorded(Collection<? extends DayEntry> entries) {
		return entries.stream().anyMatch(entry -> entry.getStatus() != RecordStatus.PENDING);
	}

	/** The client must send the version it loaded; otherwise someone changed it meanwhile. */
	static void checkVersion(DayEntry entry, Long version) {
		if (entry.getVersion() != version) {
			throw new ObjectOptimisticLockingFailureException(entry.getClass(), entry.getId());
		}
	}

	/** Skips it, or takes its answer back. */
	static void clear(DayEntry entry, RecordStatus status) {
		if (!entry.isPlanned()) {
			throw new BusinessRuleException("day.itemNotPlanned", "What the user added is deleted, not skipped",
					Map.of("id", entry.getId()));
		}
		entry.clear();
		entry.setStatus(status);
	}

	/** Only what the user added: what was planned is skipped. */
	static void checkDelete(DayEntry entry, Long version) {
		checkVersion(entry, version);
		if (entry.isPlanned()) {
			throw new BusinessRuleException("day.itemPlanned", "What was planned is skipped, not deleted",
					Map.of("id", entry.getId()));
		}
	}

	/**
	 * The same answer for several. What already has an answer keeps it, so a quick tap on one of them before is never
	 * lost. Only taking the answers back changes them, and then the versions must be the last ones. What the user added
	 * always stays.
	 *
	 * @param resource for the error when one doesn't exist
	 * @param entries  all the ones of the day, locked
	 * @param confirm  confirms one as it was planned
	 */
	static <T extends DayEntry> void answerAll(String resource, Collection<T> entries, DayAnswersRequest request,
			Consumer<T> confirm) {
		Map<Long, T> byId = entries.stream().collect(Collectors.toMap(DayEntry::getId, Function.identity()));
		for (DayAnswersRequest.ItemVersion answer : request.items()) {
			T entry = byId.get(answer.id());
			if (entry == null) {
				throw new ResourceNotFoundException(resource, answer.id());
			}
			boolean pending = entry.getStatus() == RecordStatus.PENDING;
			if (request.status() == RecordStatus.PENDING) {
				if (!pending && entry.isPlanned()) {
					checkVersion(entry, answer.version());
					clear(entry, RecordStatus.PENDING);
				}
			} else if (pending) {
				if (request.status() == RecordStatus.CONFIRMED) {
					confirm.accept(entry);
				} else {
					clear(entry, RecordStatus.SKIPPED);
				}
			}
		}
	}
}
