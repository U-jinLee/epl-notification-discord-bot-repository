package com.example.esketit.config;

import java.util.EnumSet;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.requests.GatewayIntent;

@Configuration
public class DiscordBotConfig {

	/**
	 * 채널에 메시지를 보내기만 하므로 추가 intent를 요청하지 않는다.
	 * (길드/채널 캐시에 필요한 GUILDS intent는 JDA가 항상 포함한다.)
	 *
	 * @throws InterruptedException 디스코드 연결 완료를 기다리는 중 인터럽트되었을 때
	 */
	@Bean
	public JDA jda(@Value("${discord.bot.token}") String discordToken) throws InterruptedException {
		return JDABuilder.createLight(discordToken, EnumSet.noneOf(GatewayIntent.class))
			.build()
			.awaitReady();
	}
}
