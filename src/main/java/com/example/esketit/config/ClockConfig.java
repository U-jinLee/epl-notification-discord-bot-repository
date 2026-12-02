package com.example.esketit.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

	/** football-data.org의 날짜 기준이 UTC라서 UTC 시계를 쓴다. */
	@Bean
	public Clock clock() {
		return Clock.systemUTC();
	}
}
