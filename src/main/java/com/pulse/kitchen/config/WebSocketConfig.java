package com.pulse.kitchen.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WebSocket me STOMP për ekranet e kuzhinës.
 *
 * Broker-i i thjeshtë në memorie mjafton për një server të vetëm.
 * Kur të kalojmë në disa replika, kjo zëvendësohet me një broker të
 * jashtëm (Redis pub/sub ose RabbitMQ) — përndryshe një porosi e
 * dërguar te replika A nuk do të mbërrinte te KDS-ja e lidhur me B.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // Ekranet abonohen te /topic/kitchen/{locationId}
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*");   // shtrëngohet para prodhimit
    }
}