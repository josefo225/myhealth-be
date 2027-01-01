package com.shk.myhealth.controller;

import java.time.LocalDate;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shk.myhealth.dto.request.DayAnswerRequest;
import com.shk.myhealth.dto.request.DayAnswersRequest;
import com.shk.myhealth.dto.request.DayItemCreateRequest;
import com.shk.myhealth.dto.request.WatchRequest;
import com.shk.myhealth.dto.response.DayResponse;
import com.shk.myhealth.service.DayService;

import jakarta.validation.Valid;

/**
 * The daily record. Every change answers with the complete day, read after the change is saved: at the same moment there
 * can be others of the same day.
 */
@RestController
@RequestMapping("/api/v1/days/{date}")
public class DayController {

	private final DayService dayService;

	public DayController(DayService dayService) {
		this.dayService = dayService;
	}

	/** Never opens the day. */
	@GetMapping
	DayResponse get(@PathVariable LocalDate date) {
		return dayService.get(date);
	}

	/** Opens the day. The first time it copies the plan; repeating it changes nothing. */
	@PutMapping
	ResponseEntity<DayResponse> open(@PathVariable LocalDate date) {
		boolean created = dayService.open(date);
		return ResponseEntity.status(created ? HttpStatus.CREATED : HttpStatus.OK).body(dayService.get(date));
	}

	@PostMapping("/copy-plan")
	DayResponse copyPlan(@PathVariable LocalDate date) {
		dayService.copyPlan(date);
		return dayService.get(date);
	}

	/** The active calories of the user's watch. */
	@PutMapping("/watch")
	DayResponse saveWatch(@PathVariable LocalDate date, @Valid @RequestBody WatchRequest request) {
		dayService.saveWatch(date, request.activeKcal(), request.version());
		return dayService.get(date);
	}

	@DeleteMapping("/watch")
	DayResponse deleteWatch(@PathVariable LocalDate date, @RequestParam Long version) {
		dayService.saveWatch(date, null, version);
		return dayService.get(date);
	}

	@PostMapping("/items")
	@ResponseStatus(HttpStatus.CREATED)
	DayResponse add(@PathVariable LocalDate date, @Valid @RequestBody DayItemCreateRequest request) {
		dayService.add(date, request);
		return dayService.get(date);
	}

	@PatchMapping("/items")
	DayResponse answerAll(@PathVariable LocalDate date, @Valid @RequestBody DayAnswersRequest request) {
		dayService.answerAll(date, request);
		return dayService.get(date);
	}

	@PutMapping("/items/{id}")
	DayResponse answer(@PathVariable LocalDate date, @PathVariable Long id,
			@Valid @RequestBody DayAnswerRequest request) {
		dayService.answer(date, id, request);
		return dayService.get(date);
	}

	@DeleteMapping("/items/{id}")
	DayResponse delete(@PathVariable LocalDate date, @PathVariable Long id, @RequestParam Long version) {
		dayService.delete(date, id, version);
		return dayService.get(date);
	}
}
