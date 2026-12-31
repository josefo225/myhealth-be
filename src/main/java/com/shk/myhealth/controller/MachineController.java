package com.shk.myhealth.controller;

import java.util.List;
import java.util.stream.Stream;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shk.myhealth.dto.response.MachineResponse;
import com.shk.myhealth.entity.Machine;

/** The machines a weight can come from, so the frontend knows which fields to show. */
@RestController
@RequestMapping("/api/v1/machines")
public class MachineController {

	@GetMapping
	List<MachineResponse> list() {
		return Stream.of(Machine.values()).map(MachineResponse::of).toList();
	}
}
