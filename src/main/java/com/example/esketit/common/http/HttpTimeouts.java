package com.example.esketit.common.http;

import java.time.Duration;

import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

/**
 * 외부 HTTP 호출에 쓰는 타임아웃. 아침 브리핑은 스케줄러 스레드 하나에서 차례로 돌기 때문에,
 * 응답 없는 서버 하나가 그날 모든 리그의 브리핑을 막지 않도록 모든 RestClient에 적용한다.
 */
public final class HttpTimeouts {

	public static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
	public static final Duration READ_TIMEOUT = Duration.ofSeconds(15);

	private HttpTimeouts() {
		throw new AssertionError();
	}

	public static ClientHttpRequestFactory requestFactory() {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(CONNECT_TIMEOUT);
		factory.setReadTimeout(READ_TIMEOUT);
		return factory;
	}
}
