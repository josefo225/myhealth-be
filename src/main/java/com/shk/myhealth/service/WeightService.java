package com.shk.myhealth.service;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.config.Limits;
import com.shk.myhealth.dto.request.WeightCreateRequest;
import com.shk.myhealth.dto.request.WeightUpdateRequest;
import com.shk.myhealth.dto.response.WeightResponse;
import com.shk.myhealth.entity.Weight;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.mapper.WeightMapper;
import com.shk.myhealth.repository.WeightRepository;

/** The current user's weights: at most one per day, never in the future. */
@Service
@Transactional(readOnly = true)
public class WeightService {

	/**
	 * The time zone where each day starts first. The server doesn't know the user's zone, so a
	 * date is only in the future when it hasn't started anywhere.
	 */
	private static final ZoneOffset EARLIEST_ZONE = ZoneOffset.ofHours(14);

	private static final Logger log = LoggerFactory.getLogger(WeightService.class);

	private final WeightRepository weightRepository;
	private final WeightMapper weightMapper;
	private final CurrentUser currentUser;

	public WeightService(WeightRepository weightRepository, WeightMapper weightMapper, CurrentUser currentUser) {
		this.weightRepository = weightRepository;
		this.weightMapper = weightMapper;
		this.currentUser = currentUser;
	}

	/**
	 * @param from optional filter: first day, included
	 * @param to   optional filter: last day, included
	 */
	public Page<WeightResponse> list(LocalDate from, LocalDate to, Pageable pageable) {
		return weightRepository.search(currentUser.id(), from, to, pageable).map(weightMapper::toResponse);
	}

	public WeightResponse get(Long id) {
		return weightMapper.toResponse(find(id));
	}

	@Transactional
	public WeightResponse create(WeightCreateRequest request) {
		checkDate(request.date());
		if (weightRepository.existsByUserIdAndDate(currentUser.id(), request.date())) {
			throw dateTaken(request.date());
		}
		Weight weight = weightMapper.toEntity(request);
		weight.setUserId(currentUser.id());
		Weight saved = weightRepository.save(weight);
		log.info("Weight created: id={}", saved.getId());
		return weightMapper.toResponse(saved);
	}

	@Transactional
	public WeightResponse update(Long id, WeightUpdateRequest request) {
		Weight weight = find(id);
		// The client must send the version it loaded; otherwise someone changed it meanwhile.
		if (weight.getVersion() != request.version()) {
			throw new ObjectOptimisticLockingFailureException(Weight.class, id);
		}
		checkDate(request.date());
		if (weightRepository.existsByUserIdAndDateAndIdNot(currentUser.id(), request.date(), id)) {
			throw dateTaken(request.date());
		}
		weightMapper.update(request, weight);
		// Flushes so the response carries the new version.
		WeightResponse response = weightMapper.toResponse(weightRepository.saveAndFlush(weight));
		log.info("Weight updated: id={}", id);
		return response;
	}

	/** A real delete: a weight typed by mistake has no value to keep. */
	@Transactional
	public void delete(Long id) {
		weightRepository.delete(find(id));
		log.info("Weight deleted: id={}", id);
	}

	private Weight find(Long id) {
		return weightRepository.findByIdAndUserId(id, currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("Weight", id));
	}

	private static void checkDate(LocalDate date) {
		if (date.isBefore(Limits.OLDEST_DATE)) {
			throw new BusinessRuleException("weight.dateTooOld",
					"The date can't be before " + Limits.OLDEST_DATE + ": " + date,
					Map.of("date", date, "min", Limits.OLDEST_DATE));
		}
		if (date.isAfter(LocalDate.now(EARLIEST_ZONE))) {
			throw new BusinessRuleException("weight.futureDate", "The date is in the future: " + date,
					Map.of("date", date));
		}
	}

	private static BusinessRuleException dateTaken(LocalDate date) {
		return new BusinessRuleException("weight.dateTaken", "There is already a weight on " + date,
				Map.of("date", date));
	}
}
