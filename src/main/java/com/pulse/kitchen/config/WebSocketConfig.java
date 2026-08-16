package com.pulse.kitchen.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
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

    private final StompAuthInterceptor authInterceptor;

    public WebSocketConfig(StompAuthInterceptor authInterceptor) {
        this.authInterceptor = authInterceptor;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                // Origjinat shtrëngohen para prodhimit — atëherë do të
                // dihen domenet e vërteta të backoffice-it dhe KDS-së.
                .setAllowedOriginPatterns("*");
    }

    /**
     * Çdo mesazh hyrës kalon nga interceptor-i: CONNECT verifikon
     * token-in, SUBSCRIBE kontrollon se destinacioni i takon tenantit.
     */
    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authInterceptor);
    }
}