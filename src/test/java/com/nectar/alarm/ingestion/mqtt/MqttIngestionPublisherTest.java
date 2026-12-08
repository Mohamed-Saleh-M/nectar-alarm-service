package com.nectar.alarm.ingestion.mqtt;

import com.nectar.alarm.common.InvalidPayloadException;
import com.nectar.alarm.common.InvalidStateTransitionException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.integration.mqtt.support.MqttHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MqttIngestionPublisherTest {

    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneOffset.UTC);

    @Test
    @SuppressWarnings("unchecked")
    void publishesPayloadToResolvedTopicWhenMqttEnabled() {
        MessageChannel channel = mock(MessageChannel.class);
        when(channel.send(any())).thenReturn(true);
        ObjectProvider<MessageChannel> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(channel);

        MqttProperties props = new MqttProperties(true, "tcp://mosquitto:1883", "nectar", "nectar/ingest/+");
        MqttIngestionPublisher publisher = new MqttIngestionPublisher(props, provider, FIXED_CLOCK);

        MqttPublishResult result = publisher.publish("temperature", "{\"devId\":\"TMP-101\"}");

        ArgumentCaptor<Message<?>> captor = ArgumentCaptor.forClass(Message.class);
        verify(channel).send(captor.capture());

        assertThat(result.topic()).isEqualTo("nectar/ingest/temperature");
        assertThat(result.deviceType()).isEqualTo("temperature");
        assertThat(result.status()).isEqualTo("PUBLISHED");
        assertThat(captor.getValue().getHeaders().get(MqttHeaders.TOPIC)).isEqualTo("nectar/ingest/temperature");
        assertThat(captor.getValue().getPayload()).isEqualTo("{\"devId\":\"TMP-101\"}");
    }

    @Test
    @SuppressWarnings("unchecked")
    void rejectsBlankPayloadWithBadRequest() {
        MessageChannel channel = mock(MessageChannel.class);
        ObjectProvider<MessageChannel> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(channel);

        MqttProperties props = new MqttProperties(true, "tcp://mosquitto:1883", "nectar", "nectar/ingest/+");
        MqttIngestionPublisher publisher = new MqttIngestionPublisher(props, provider, FIXED_CLOCK);

        assertThatThrownBy(() -> publisher.publish("temperature", "   "))
                .isInstanceOf(InvalidPayloadException.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void rejectsPublishWhenMqttIsDisabled() {
        ObjectProvider<MessageChannel> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);

        MqttProperties props = new MqttProperties(false, "tcp://localhost:1883", "nectar", "nectar/ingest/+");
        MqttIngestionPublisher publisher = new MqttIngestionPublisher(props, provider, FIXED_CLOCK);

        assertThat(publisher.status().enabled()).isFalse();
        assertThatThrownBy(() -> publisher.publish("fcu", "{\"serial\":\"FCU-301\"}"))
                .isInstanceOf(InvalidStateTransitionException.class);
    }
}
