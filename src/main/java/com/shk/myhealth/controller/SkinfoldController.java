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

import com.shk.myhealth.dto.request.SkinfoldCreateRequest;
import com.shk.myhealth.dto.request.SkinfoldUpdateRequest;
import com.shk.myhealth.dto.response.SkinfoldResponse;
import com.shk.myhealth.service.SkinfoldService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/skinfolds")
public class SkinfoldController {

	private final SkinfoldService skinfoldService;

	public SkinfoldController(SkinfoldService skinfoldService) {
		this.skinfoldService = skinfoldService;
	}

	@GetMapping
	PagedModel<SkinfoldResponse> list(@RequestParam(required = false) LocalDate from,
			@RequestParam(required = false) LocalDate to,
			@SortDefault(sort = "date", direction = Sort.Direction.DESC) Pageable pageable) {
		return new PagedModel<>(skinfoldService.list(from, to, pageable));
	}

	@GetMapping("/{id}")
	SkinfoldResponse get(@PathVariable Long id) {
		return skinfoldService.get(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	SkinfoldResponse create(@Valid @RequestBody SkinfoldCreateRequest request) {
		return skinfoldService.create(request);
	}

	@PutMapping("/{id}")
	SkinfoldResponse update(@PathVariable Long id, @Valid @RequestBody SkinfoldUpdateRequest request) {
		return skinfoldService.update(id, request);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable Long id) {
		skinfoldService.delete(id);
	}
}
