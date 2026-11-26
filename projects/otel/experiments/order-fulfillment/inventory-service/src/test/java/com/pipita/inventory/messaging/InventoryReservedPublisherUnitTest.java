package com.pipita.inventory.messaging;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import com.pipita.inventory.event.InventoryReserved;
import com.pipita.inventory.messaging.exception.PublicationRejectedException;

import tools.jackson.databind.ObjectMapper;

class InventoryReservedPublisherUnitTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final RabbitTemplate template = mock(RabbitTemplate.class);
    private final InventoryReservedPublisher publisher = new InventoryReservedPublisher(template, mapper, "test",
            "test");

    @Test
    void failsWhenTemplateSendsNackSignal() {
        doAnswer(
                invocation -> {
                    CorrelationData correlation = invocation.getArgument(3);
                    correlation.getFuture().complete(new CorrelationData.Confirm(false, "Simulated broker rejection"));
                    return null;
                }).when(template).send(any(), any(), any(), any());
        var event = new InventoryReserved(UUID.randomUUID(), "BOOK-TEST", 10L);

        assertThrows(PublicationRejectedException.class, () -> publisher.publish(event));
    }
}
