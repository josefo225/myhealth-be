package com.shk.myhealth.client.usda;

/**
 * The USDA's service can't answer now. Maps to 503, with the code {@code usda.unavailable} or
 * {@code usda.limit} (too many searches in the last hour).
 */
public class UsdaException extends RuntimeException {

	private final String code;

	public UsdaException(String code, String message) {
		super(message);
		this.code = code;
	}

	public String getCode() {
		return code;
	}
}
