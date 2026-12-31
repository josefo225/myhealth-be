package com.shk.myhealth.service;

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
import com.shk.myhealth.dto.request.TapeMeasureCreateRequest;
import com.shk.myhealth.dto.request.TapeMeasureUpdateRequest;
import com.shk.myhealth.dto.response.TapeMeasureResponse;
import com.shk.myhealth.entity.Measures;
import com.shk.myhealth.entity.TapeMeasure;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.mapper.TapeMeasureMapper;
import com.shk.myhealth.repository.TapeMeasureRepository;

/** The current user's tape measures: at most one record per day, never in the future. */
@Service
@Transactional(readOnly = true)
public class TapeMeasureService {

	private static final Logger log = LoggerFactory.getLogger(TapeMeasureService.class);
	private static final String RESOURCE = "tapeMeasure";
	private static final Measures EMPTY = new Measures(null, null, null, null, null, null, null, null, null, null, null,
			null, null);

	private final TapeMeasureRepository tapeMeasureRepository;
	private final TapeMeasureMapper tapeMeasureMapper;
	private final CurrentUser currentUser;

	public TapeMeasureService(TapeMeasureRepository tapeMeasureRepository, TapeMeasureMapper tapeMeasureMapper,
			CurrentUser currentUser) {
		this.tapeMeasureRepository = tapeMeasureRepository;
		this.tapeMeasureMapper = tapeMeasureMapper;
		this.currentUser = currentUser;
	}

	/**
	 * @param from optional filter: first day, included
	 * @param to   optional filter: last day, included
	 */
	public Page<TapeMeasureResponse> list(LocalDate from, LocalDate to, Pageable pageable) {
		return tapeMeasureRepository.search(currentUser.id(), from, to, pageable).map(this::toResponse);
	}

	public TapeMeasureResponse get(Long id) {
		return toResponse(find(id));
	}

	@Transactional
	public TapeMeasureResponse create(TapeMeasureCreateRequest request) {
		DateRules.check(RESOURCE, request.date());
		checkMeasures(request.measures());
		if (tapeMeasureRepository.existsByUserIdAndDate(currentUser.id(), request.date())) {
			throw DateRules.taken(RESOURCE, request.date());
		}
		TapeMeasure tapeMeasure = tapeMeasureMapper.toEntity(request);
		tapeMeasure.setUserId(currentUser.id());
		TapeMeasure saved = tapeMeasureRepository.save(tapeMeasure);
		log.info("Tape measure created: id={}", saved.getId());
		return toResponse(saved);
	}

	@Transactional
	public TapeMeasureResponse update(Long id, TapeMeasureUpdateRequest request) {
		TapeMeasure tapeMeasure = find(id);
		// The client must send the version it loaded; otherwise someone changed it meanwhile.
		if (tapeMeasure.getVersion() != request.version()) {
			throw new ObjectOptimisticLockingFailureException(TapeMeasure.class, id);
		}
		DateRules.check(RESOURCE, request.date());
		checkMeasures(request.measures());
		if (tapeMeasureRepository.existsByUserIdAndDateAndIdNot(currentUser.id(), request.date(), id)) {
			throw DateRules.taken(RESOURCE, request.date());
		}
		tapeMeasureMapper.update(request, tapeMeasure);
		// Flushes so the response carries the new version.
		TapeMeasure saved = tapeMeasureRepository.saveAndFlush(tapeMeasure);
		log.info("Tape measure updated: id={}", id);
		return toResponse(saved);
	}

	/** A real delete: a measurement typed by mistake has no value to keep. */
	@Transactional
	public void delete(Long id) {
		tapeMeasureRepository.delete(find(id));
		log.info("Tape measure deleted: id={}", id);
	}

	private TapeMeasure find(Long id) {
		return tapeMeasureRepository.findByIdAndUserId(id, currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("TapeMeasure", id));
	}

	private TapeMeasureResponse toResponse(TapeMeasure tapeMeasure) {
		Measures measures = tapeMeasure.getMeasures();
		return tapeMeasureMapper.toResponse(tapeMeasure,
				BodyCalculator.waistHipRatio(measures.waistCm(), measures.hipsCm()));
	}

	private static void checkMeasures(Measures measures) {
		if (measures.equals(EMPTY)) {
			throw new BusinessRuleException("tapeMeasure.empty", "Send at least one measure", Map.of());
		}
	}
}
