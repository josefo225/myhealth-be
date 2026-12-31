package com.shk.myhealth.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.dto.request.SkinfoldCreateRequest;
import com.shk.myhealth.dto.request.SkinfoldUpdateRequest;
import com.shk.myhealth.dto.response.SkinfoldResponse;
import com.shk.myhealth.dto.response.SkinfoldResult;
import com.shk.myhealth.entity.Folds;
import com.shk.myhealth.entity.Profile;
import com.shk.myhealth.entity.Skinfold;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.mapper.SkinfoldMapper;
import com.shk.myhealth.repository.ProfileRepository;
import com.shk.myhealth.repository.SkinfoldRepository;
import com.shk.myhealth.repository.SkinfoldWeight;

/** The current user's skinfold sessions: at most one per day, never in the future. The body fat is never saved. */
@Service
@Transactional(readOnly = true)
public class SkinfoldService {

	private static final Logger log = LoggerFactory.getLogger(SkinfoldService.class);
	private static final String RESOURCE = "skinfold";

	private final SkinfoldRepository skinfoldRepository;
	private final ProfileRepository profileRepository;
	private final SkinfoldMapper skinfoldMapper;
	private final CurrentUser currentUser;

	public SkinfoldService(SkinfoldRepository skinfoldRepository, ProfileRepository profileRepository,
			SkinfoldMapper skinfoldMapper, CurrentUser currentUser) {
		this.skinfoldRepository = skinfoldRepository;
		this.profileRepository = profileRepository;
		this.skinfoldMapper = skinfoldMapper;
		this.currentUser = currentUser;
	}

	/**
	 * @param from optional filter: first day, included
	 * @param to   optional filter: last day, included
	 */
	public Page<SkinfoldResponse> list(LocalDate from, LocalDate to, Pageable pageable) {
		Page<Skinfold> page = skinfoldRepository.search(currentUser.id(), from, to, pageable);
		if (page.isEmpty()) {
			return page.map(skinfold -> null);
		}
		Profile profile = profile();
		Map<Long, SkinfoldWeight> weights = skinfoldRepository
				.findWeights(page.map(Skinfold::getId).getContent()).stream()
				.collect(Collectors.toMap(SkinfoldWeight::getSkinfoldId, Function.identity()));
		return page.map(skinfold -> toResponse(skinfold, profile, weights.get(skinfold.getId())));
	}

	public SkinfoldResponse get(Long id) {
		return toResponse(find(id), profile());
	}

	@Transactional
	public SkinfoldResponse create(SkinfoldCreateRequest request) {
		DateRules.check(RESOURCE, request.date());
		Profile profile = profile();
		checkFolds(request.folds(), profile);
		if (skinfoldRepository.existsByUserIdAndDate(currentUser.id(), request.date())) {
			throw DateRules.taken(RESOURCE, request.date());
		}
		Skinfold skinfold = skinfoldMapper.toEntity(request);
		skinfold.setUserId(currentUser.id());
		Skinfold saved = skinfoldRepository.save(skinfold);
		log.info("Skinfold created: id={}", saved.getId());
		return toResponse(saved, profile);
	}

	@Transactional
	public SkinfoldResponse update(Long id, SkinfoldUpdateRequest request) {
		Skinfold skinfold = find(id);
		// The client must send the version it loaded; otherwise someone changed it meanwhile.
		if (skinfold.getVersion() != request.version()) {
			throw new ObjectOptimisticLockingFailureException(Skinfold.class, id);
		}
		DateRules.check(RESOURCE, request.date());
		Profile profile = profile();
		checkFolds(request.folds(), profile);
		if (skinfoldRepository.existsByUserIdAndDateAndIdNot(currentUser.id(), request.date(), id)) {
			throw DateRules.taken(RESOURCE, request.date());
		}
		skinfoldMapper.update(request, skinfold);
		// Flushes so the response carries the new version.
		Skinfold saved = skinfoldRepository.saveAndFlush(skinfold);
		log.info("Skinfold updated: id={}", id);
		return toResponse(saved, profile);
	}

	/** A real delete: a measurement typed by mistake has no value to keep. */
	@Transactional
	public void delete(Long id) {
		skinfoldRepository.delete(find(id));
		log.info("Skinfold deleted: id={}", id);
	}

	private Skinfold find(Long id) {
		return skinfoldRepository.findByIdAndUserId(id, currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("Skinfold", id));
	}

	private Profile profile() {
		return profileRepository.findByUserId(currentUser.id()).orElseThrow(() -> new BusinessRuleException(
				"skinfold.profileMissing", "The body fat needs the profile", Map.of()));
	}

	private SkinfoldResponse toResponse(Skinfold skinfold, Profile profile) {
		Optional<SkinfoldWeight> weight = skinfoldRepository.findWeights(List.of(skinfold.getId())).stream().findFirst();
		return toResponse(skinfold, profile, weight.orElse(null));
	}

	/** @param weight {@code null} without a weight up to that day */
	private SkinfoldResponse toResponse(Skinfold skinfold, Profile profile, SkinfoldWeight weight) {
		var kilos = weight == null ? null : weight.getKilos();
		List<SkinfoldResult> results = SkinfoldCalculator.results(skinfold.getFolds(), profile.getSex(),
				profile.getBirthDate(), skinfold.getDate(), kilos);
		return skinfoldMapper.toResponse(skinfold, results, kilos, weight == null ? null : weight.getDate());
	}

	private static void checkFolds(Folds folds, Profile profile) {
		if (SkinfoldCalculator.methods(folds, profile.getSex()).isEmpty()) {
			throw new BusinessRuleException("skinfold.foldsMissing", "Send all the folds of at least one method",
					Map.of());
		}
	}
}
