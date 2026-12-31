package com.shk.myhealth.controller;

import java.util.List;
import java.util.stream.Stream;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shk.myhealth.dto.response.SkinfoldMethodResponse;
import com.shk.myhealth.entity.SkinfoldMethod;

/** The skinfold methods, so the frontend knows which folds to ask for. */
@RestController
@RequestMapping("/api/v1/skinfold-methods")
public class SkinfoldMethodController {

	@GetMapping
	List<SkinfoldMethodResponse> list() {
		return Stream.of(SkinfoldMethod.values()).map(SkinfoldMethodResponse::of).toList();
	}
}
