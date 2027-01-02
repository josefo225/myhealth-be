package com.shk.myhealth.client.usda;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.http.client.autoconfigure.HttpClientAutoConfiguration;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

/** The client as Spring creates it, with the settings of application.properties. */
@SpringBootTest(classes = { HttpClientAutoConfiguration.class, RestClientAutoConfiguration.class, UsdaClient.class },
		webEnvironment = WebEnvironment.NONE, properties = "myhealth.usda.api-key=invented")
class UsdaClientSettingsTest {

	@Autowired
	private UsdaClient client;

	@Test
	void theUserWaits5SecondsAtMost() {
		assertThat(ReflectionTestUtils.getField(client, "timeLimit")).isEqualTo(Duration.ofSeconds(5));
	}
}
