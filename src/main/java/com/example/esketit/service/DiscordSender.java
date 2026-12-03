package com.example.esketit.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.utils.FileUpload;

import lombok.extern.slf4j.Slf4j;

/**
 * DiscordSender는 설정된 Discord 채널에 임베드 메시지를 전송하는 서비스입니다.
 */
@Slf4j
@Component
public class DiscordSender {

	private final JDA jda;
	private final String channelId;

	public DiscordSender(JDA jda, @Value("${discord.bot.channel.id}") String channelId) {
		this.jda = jda;
		this.channelId = channelId;
	}

	/**
	 * 임베드를 첨부 파일과 함께 설정된 채널로 전송한다.
	 * 전송은 비동기로 이루어지며 성공/실패는 로그로 남긴다.
	 *
	 * @param files 임베드가 {@code attachment://파일명}으로 가리키는 첨부 파일, 없으면 빈 리스트
	 * @throws IllegalStateException 설정된 채널 ID로 봇이 접근할 수 있는 텍스트 채널을 찾지 못했을 때
	 */
	public void send(MessageEmbed embed, List<FileUpload> files) {
		channel().sendMessageEmbeds(embed).addFiles(files).queue(
			success -> log.info("Embed sent: {}", embed.getTitle()),
			error -> log.error("Failed to send embed: {}", embed.getTitle(), error)
		);
	}

	/**
	 * 보낼 채널이 있는지 미리 확인한다. API 호출이나 이모지 등록처럼 비용이 드는 작업 전에 부른다.
	 *
	 * @throws IllegalStateException 설정된 채널 ID로 봇이 접근할 수 있는 텍스트 채널을 찾지 못했을 때
	 */
	public void checkChannel() {
		channel();
	}

	private TextChannel channel() {
		TextChannel channel = this.jda.getTextChannelById(this.channelId);
		if (channel == null) {
			throw new IllegalStateException(
				"봇이 접근할 수 있는 텍스트 채널이 아닙니다: channelId=" + this.channelId);
		}
		return channel;
	}
}
