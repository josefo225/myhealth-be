package com.shk.myhealth.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shk.myhealth.dto.request.ProfileCreateRequest;
import com.shk.myhealth.dto.request.ProfileUpdateRequest;
import com.shk.myhealth.dto.response.ProfileResponse;
import com.shk.myhealth.service.ProfileService;

import jakarta.validation.Valid;

/** The current user's only profile, so its address has no id. */
@RestController
@RequestMapping("/api/v1/profile")
public class ProfileController {

	private final ProfileService profileService;

	public ProfileController(ProfileService profileService) {
		this.profileService = profileService;
	}

	@GetMapping
	ProfileResponse get() {
		return profileService.get();
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	ProfileResponse create(@Valid @RequestBody ProfileCreateRequest request) {
		return profileService.create(request);
	}

	@PutMapping
	ProfileResponse update(@Valid @RequestBody ProfileUpdateRequest request) {
		return profileService.update(request);
	}
}
