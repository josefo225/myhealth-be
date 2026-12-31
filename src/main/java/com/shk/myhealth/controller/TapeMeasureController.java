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

import com.shk.myhealth.dto.request.TapeMeasureCreateRequest;
import com.shk.myhealth.dto.request.TapeMeasureUpdateRequest;
import com.shk.myhealth.dto.response.TapeMeasureResponse;
import com.shk.myhealth.service.TapeMeasureService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/tape-measures")
public class TapeMeasureController {

	private final TapeMeasureService tapeMeasureService;

	public TapeMeasureController(TapeMeasureService tapeMeasureService) {
		this.tapeMeasureService = tapeMeasureService;
	}

	@GetMapping
	PagedModel<TapeMeasureResponse> list(@RequestParam(required = false) LocalDate from,
			@RequestParam(required = false) LocalDate to,
			@SortDefault(sort = "date", direction = Sort.Direction.DESC) Pageable pageable) {
		return new PagedModel<>(tapeMeasureService.list(from, to, pageable));
	}

	@GetMapping("/{id}")
	TapeMeasureResponse get(@PathVariable Long id) {
		return tapeMeasureService.get(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	TapeMeasureResponse create(@Valid @RequestBody TapeMeasureCreateRequest request) {
		return tapeMeasureService.create(request);
	}

	@PutMapping("/{id}")
	TapeMeasureResponse update(@PathVariable Long id, @Valid @RequestBody TapeMeasureUpdateRequest request) {
		return tapeMeasureService.update(id, request);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable Long id) {
		tapeMeasureService.delete(id);
	}
}
