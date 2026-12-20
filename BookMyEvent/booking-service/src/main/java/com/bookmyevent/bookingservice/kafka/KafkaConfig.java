package com.bookmyevent.bookingservice.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaConfig {

	// KafkaAdmin (auto-configured) creates these topics on startup if missing.
	// 3 partitions -> up to 3 consumer instances of a group can process in parallel.
	@Bean
	public NewTopic bookingCreatedTopic() {
		return TopicBuilder.name(Topics.BOOKING_CREATED).partitions(3).replicas(1).build();
	}

	@Bean
	public NewTopic paymentResultTopic() {
		return TopicBuilder.name(Topics.PAYMENT_RESULT).partitions(3).replicas(1).build();
	}

	@Bean
	public NewTopic bookingFinalizedTopic() {
		return TopicBuilder.name(Topics.BOOKING_FINALIZED).partitions(3).replicas(1).build();
	}

	/**
	 * Consumer error handling: retry 3 times (1s apart), then send the message to "<topic>-dlt"
	 * (Dead Letter Topic) so ONE bad message can't block the partition forever ("poison pill").
	 */
	@Bean
	public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> template) {
		return new DefaultErrorHandler(new DeadLetterPublishingRecoverer(template), new FixedBackOff(1000L, 3));
	}
}
