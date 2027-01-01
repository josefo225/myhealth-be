package com.shk.myhealth.service;

import java.util.Map;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.config.Limits;
import com.shk.myhealth.dto.request.StrengthExerciseActiveRequest;
import com.shk.myhealth.dto.request.StrengthExerciseCreateRequest;
import com.shk.myhealth.dto.request.StrengthExerciseUpdateRequest;
import com.shk.myhealth.dto.response.OwnStrengthExerciseResponse;
import com.shk.myhealth.dto.response.StrengthExerciseListResponse;
import com.shk.myhealth.entity.OwnStrengthExercise;
import com.shk.myhealth.entity.StrengthExercise;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.mapper.StrengthExerciseMapper;
import com.shk.myhealth.repository.OwnStrengthExerciseRepository;

/**
 * The fixed strength exercises and the current user's own ones. The names of the own ones can't repeat, ignoring case
 * and accents, hidden ones included.
 */
@Service
@Transactional(readOnly = true)
public class StrengthExerciseService {

	private static final Logger log = LoggerFactory.getLogger(StrengthExerciseService.class);

	private final OwnStrengthExerciseRepository ownRepository;
	private final StrengthExerciseMapper mapper;
	private final CurrentUser currentUser;

	public StrengthExerciseService(OwnStrengthExerciseRepository ownRepository, StrengthExerciseMapper mapper,
			CurrentUser currentUser) {
		this.ownRepository = ownRepository;
		this.mapper = mapper;
		this.currentUser = currentUser;
	}

	/** All of them, without pages: the frontend searches by the translated names, so it needs the complete list. */
	public StrengthExerciseListResponse list() {
		return new StrengthExerciseListResponse(
				Stream.of(StrengthExercise.values()).map(StrengthExerciseListResponse.Fixed::new).toList(),
				ownRepository.findByUserIdOrderByName(currentUser.id()).stream().map(mapper::toResponse).toList());
	}

	@Transactional
	public OwnStrengthExerciseResponse create(StrengthExerciseCreateRequest request) {
		checkNameFree(request.name(), null);
		if (ownRepository.countByUserId(currentUser.id()) >= Limits.MAX_OWN_STRENGTH_EXERCISES) {
			throw new BusinessRuleException("strengthExercise.tooMany", "The user already has too many own exercises",
					Map.of("max", Limits.MAX_OWN_STRENGTH_EXERCISES));
		}
		OwnStrengthExercise exercise = mapper.toEntity(request);
		exercise.setUserId(currentUser.id());
		OwnStrengthExercise saved = ownRepository.save(exercise);
		log.info("Strength exercise created: id={}", saved.getId());
		return mapper.toResponse(saved);
	}

	@Transactional
	public OwnStrengthExerciseResponse update(Long id, StrengthExerciseUpdateRequest request) {
		OwnStrengthExercise exercise = find(id, request.version());
		checkNameFree(request.name(), id);
		mapper.update(request, exercise);
		// Flushes so the response carries the new version.
		OwnStrengthExerciseResponse response = mapper.toResponse(ownRepository.saveAndFlush(exercise));
		log.info("Strength exercise updated: id={}", id);
		return response;
	}

	@Transactional
	public OwnStrengthExerciseResponse changeActive(Long id, StrengthExerciseActiveRequest request) {
		OwnStrengthExercise exercise = find(id, request.version());
		exercise.setActive(request.active());
		OwnStrengthExerciseResponse response = mapper.toResponse(ownRepository.saveAndFlush(exercise));
		log.info("Strength exercise {}: id={}", request.active() ? "shown" : "hidden", id);
		return response;
	}

	/** @param version the one that the client loaded; with another one, someone changed it meanwhile */
	private OwnStrengthExercise find(Long id, long version) {
		OwnStrengthExercise exercise = ownRepository.findByIdAndUserId(id, currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("StrengthExercise", id));
		if (exercise.getVersion() != version) {
			throw new ObjectOptimisticLockingFailureException(OwnStrengthExercise.class, id);
		}
		return exercise;
	}

	private void checkNameFree(String name, Long excludedId) {
		ownRepository.findSameName(currentUser.id(), name).stream()
				.filter(exercise -> !exercise.getId().equals(excludedId)).findFirst().ifPresent(exercise -> {
					throw new BusinessRuleException("strengthExercise.nameTaken",
							"There is already a strength exercise with this name",
							Map.of("id", exercise.getId(), "name", exercise.getName(), "active", exercise.isActive()));
				});
	}
}
