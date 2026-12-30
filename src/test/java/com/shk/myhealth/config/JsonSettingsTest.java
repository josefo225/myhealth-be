package com.shk.myhealth.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import com.shk.myhealth.entity.Sex;

import tools.jackson.databind.DatabindException;
import tools.jackson.databind.json.JsonMapper;

/** The JSON settings of application.properties. */
@SpringJUnitConfig(classes = JacksonAutoConfiguration.class, initializers = ConfigDataApplicationContextInitializer.class)
class JsonSettingsTest {

	@Autowired
	private JsonMapper mapper;

	@Test
	void anEnumIsOnlyAcceptedByItsName() {
		assertThat(mapper.readValue("\"FEMALE\"", Sex.class)).isEqualTo(Sex.FEMALE);
		assertThatThrownBy(() -> mapper.readValue("0", Sex.class)).isInstanceOf(DatabindException.class);
	}
}
