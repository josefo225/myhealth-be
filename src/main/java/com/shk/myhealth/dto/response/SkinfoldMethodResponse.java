package com.shk.myhealth.dto.response;

import java.util.List;

import com.shk.myhealth.entity.Sex;
import com.shk.myhealth.entity.SkinfoldMethod;

/** A method and the folds it needs for each sex, in order. */
public record SkinfoldMethodResponse(SkinfoldMethod method, List<String> maleFolds, List<String> femaleFolds) {

	public static SkinfoldMethodResponse of(SkinfoldMethod method) {
		return new SkinfoldMethodResponse(method, method.getFolds(Sex.MALE), method.getFolds(Sex.FEMALE));
	}
}
