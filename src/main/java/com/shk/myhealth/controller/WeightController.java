package com.shk.myhealth.controller;

import java.time.LocalDate;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.data.web.SortDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shk.myhealth.dto.request.WeightCreateRequest;
import com.shk.myhealth.dto.request.WeightUpdateRequest;
import com.shk.myhealth.dto.response.WeightResponse;
import com.shk.myhealth.service.WeightService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/weights")
public class WeightController {

	private final WeightService weightService;

	public WeightController(WeightService weightService) {
		this.weightService = weightService;
	}

	@GetMapping
	PagedModel<WeightResponse> list(@RequestParam(required = false) LocalDate from,
			@RequestParam(required = false) LocalDate to,
			@RequestParam(defaultValue = "false") boolean onlyWithComposition,
			@SortDefault(sort = "date", direction = Sort.Direction.DESC) Pageable pageable) {
		return new PagedModel<>(weightService.list(from, to, onlyWithComposition, pageable));
	}

	@GetMapping("/{id}")
	WeightResponse get(@PathVariable Long id) {
		return weightService.get(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	WeightResponse create(@Valid @RequestBody WeightCreateRequest request) {
		return weightService.create(request);
	}

	@PutMapping("/{id}")
	WeightResponse update(@PathVariable Long id, @Valid @RequestBody WeightUpdateRequest request) {
		return weightService.update(id, request);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable Long id) {
		weightService.delete(id);
	}
}
