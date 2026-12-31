package com.shk.myhealth.dto.response;

import java.util.List;

import com.shk.myhealth.entity.Machine;

/** A machine and the fields its form shows, in order. */
public record MachineResponse(Machine machine, List<Field> fields) {

	/** @param required {@code false} for both fat fields when the user chooses one of them */
	public record Field(String name, boolean required) {
	}

	public static MachineResponse of(Machine machine) {
		boolean fatInPercent = machine.getFields().contains("fatPercent");
		return new MachineResponse(machine, machine.getFields().stream()
				.map(name -> new Field(name, name.equals("fatKilos") && !fatInPercent)).toList());
	}
}
