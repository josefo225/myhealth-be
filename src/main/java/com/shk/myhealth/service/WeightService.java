package com.shk.myhealth.service;

import java.math.BigDecimal;
import java.time.LocalDate;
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
import com.shk.myhealth.dto.request.BodyCompositionRequest;
import com.shk.myhealth.dto.request.WeightCreateRequest;
import com.shk.myhealth.dto.request.WeightUpdateRequest;
import com.shk.myhealth.dto.response.WeightResponse;
import com.shk.myhealth.entity.BodyComposition;
import com.shk.myhealth.entity.Profile;
import com.shk.myhealth.entity.Weight;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.mapper.WeightMapper;
import com.shk.myhealth.repository.ProfileRepository;
import com.shk.myhealth.repository.WeightRepository;

/** The current user's weights: at most one per day, never in the future. */
@Service
@Transactional(readOnly = true)
public class WeightService {

	private static final Logger log = LoggerFactory.getLogger(WeightService.class);

	private final WeightRepository weightRepository;
	private final ProfileRepository profileRepository;
	private final WeightMapper weightMapper;
	private final CurrentUser currentUser;

	public WeightService(WeightRepository weightRepository, ProfileRepository profileRepository,
			WeightMapper weightMapper, CurrentUser currentUser) {
		this.weightRepository = weightRepository;
		this.profileRepository = profileRepository;
		this.weightMapper = weightMapper;
		this.currentUser = currentUser;
	}

	/**
	 * @param from optional filter: first day, included
	 * @param to   optional filter: last day, included
	 * @param onlyWithComposition only the ones that come from a machine
	 */
	public Page<WeightResponse> list(LocalDate from, LocalDate to, boolean onlyWithComposition, Pageable pageable) {
		BigDecimal heightCm = heightCm();
		return weightRepository.search(currentUser.id(), from, to, onlyWithComposition, pageable)
				.map(weight -> toResponse(weight, heightCm));
	}

	public WeightResponse get(Long id) {
		return toResponse(find(id), heightCm());
	}

	@Transactional
	public WeightResponse create(WeightCreateRequest request) {
		checkDate(request.date());
		if (weightRepository.existsByUserIdAndDate(currentUser.id(), request.date())) {
			throw dateTaken(request.date());
		}
		Weight weight = weightMapper.toEntity(request);
		weight.setUserId(currentUser.id());
		weight.setComposition(composition(request.composition(), request.kilos()));
		Weight saved = weightRepository.save(weight);
		log.info("Weight created: id={}", saved.getId());
		return toResponse(saved, heightCm());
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
		weight.setComposition(composition(request.composition(), request.kilos()));
		// Flushes so the response carries the new version.
		WeightResponse response = toResponse(weightRepository.saveAndFlush(weight), heightCm());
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

	/** @return {@code null} without a profile */
	private BigDecimal heightCm() {
		return profileRepository.findByUserId(currentUser.id()).map(Profile::getHeightCm).orElse(null);
	}

	private WeightResponse toResponse(Weight weight, BigDecimal heightCm) {
		BigDecimal kilos = weight.getKilos();
		BodyComposition body = weight.getComposition();
		return weightMapper.toResponse(weight, heightCm == null ? null : BodyCalculator.bmi(kilos, heightCm),
				body == null ? null : weightMapper.toResponse(body, BodyCalculator.percents(body, kilos),
						BodyCalculator.addsUp(body, kilos)));
	}

	/** Checks the machine's values and calculates the kilos of fat when it comes in percent. */
	private BodyComposition composition(BodyCompositionRequest request, BigDecimal weightKilos) {
		if (request == null) {
			return null;
		}
		if (request.fatKilos() == null && request.fatPercent() == null) {
			throw new BusinessRuleException("weight.fatMissing", "Send the fat in kilos or in percent", Map.of());
		}
		BodyComposition body = weightMapper.toEntity(request, request.fatPercent() == null ? request.fatKilos()
				: BodyCalculator.kilos(request.fatPercent(), weightKilos));
		BodyCalculator.parts(body).forEach((field, kilos) -> {
			if (kilos != null && kilos.compareTo(weightKilos) > 0) {
				throw new BusinessRuleException("weight.partTooHeavy",
						"A part can't weigh more than the whole body: " + field, Map.of("field", field, "max", weightKilos));
			}
		});
		return body;
	}

	private static void checkDate(LocalDate date) {
		if (date.isBefore(Limits.OLDEST_DATE)) {
			throw new BusinessRuleException("weight.dateTooOld",
					"The date can't be before " + Limits.OLDEST_DATE + ": " + date,
					Map.of("date", date, "min", Limits.OLDEST_DATE));
		}
		if (date.isAfter(LocalDate.now(Limits.EARLIEST_ZONE))) {
			throw new BusinessRuleException("weight.futureDate", "The date is in the future: " + date,
					Map.of("date", date));
		}
	}

	private static BusinessRuleException dateTaken(LocalDate date) {
		return new BusinessRuleException("weight.dateTaken", "There is already a weight on " + date,
				Map.of("date", date));
	}
}
