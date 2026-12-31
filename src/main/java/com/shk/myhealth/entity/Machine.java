package com.shk.myhealth.entity;

import java.util.List;

/**
 * The machines that measure the body composition, each with the fields its form shows, in the
 * order of its printed result. The names are the ones of the request ({@code BodyCompositionRequest}).
 */
public enum Machine {
	INBODY("waterLiters", "proteinKilos", "mineralKilos", "fatKilos", "muscleKilos", "waistHipRatio",
			"visceralFatLevel", "fatFreeKilos", "restingKcal", "leanLeftArmKilos", "leanRightArmKilos",
			"leanTrunkKilos", "leanLeftLegKilos", "leanRightLegKilos", "fatLeftArmKilos", "fatRightArmKilos",
			"fatTrunkKilos", "fatLeftLegKilos", "fatRightLegKilos"),
	SMARTBODY("fatKilos", "fatFreeKilos", "waterLiters", "muscleKilos", "restingKcal", "visceralFatLevel",
			"leanRightArmKilos", "leanLeftArmKilos", "leanTrunkKilos", "leanRightLegKilos", "leanLeftLegKilos",
			"fatRightArmKilos", "fatLeftArmKilos", "fatTrunkKilos", "fatRightLegKilos", "fatLeftLegKilos"),
	/** Any other one, such as a smart scale at home. Many only show the fat in percent. */
	OTHER("fatPercent", "fatKilos", "fatFreeKilos", "waterLiters", "proteinKilos", "mineralKilos", "muscleKilos",
			"visceralFatLevel", "restingKcal", "waistHipRatio", "leanLeftArmKilos", "leanRightArmKilos",
			"leanTrunkKilos", "leanLeftLegKilos", "leanRightLegKilos", "fatLeftArmKilos", "fatRightArmKilos",
			"fatTrunkKilos", "fatLeftLegKilos", "fatRightLegKilos");

	private final List<String> fields;

	Machine(String... fields) {
		this.fields = List.of(fields);
	}

	public List<String> getFields() {
		return fields;
	}
}
