package com.example.cart.config;

import com.example.cart.dto.ProductResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.SocketOptions;
import io.lettuce.core.resource.ClientResources;
import io.lettuce.core.resource.DefaultClientResources;
import io.lettuce.core.resource.Delay;
import org.apache.commons.pool2.impl.GenericObjectPoolConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.connection.lettuce.LettucePoolingClientConfiguration;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Configuration
public class RedisConfiguration {

    @Bean(destroyMethod = "shutdown")
    ClientResources lettuceClientResources(
            @Value("${app.redis.reconnect.min-delay:1s}") Duration minDelay,
            @Value("${app.redis.reconnect.max-delay:10s}") Duration maxDelay
    ) {
        return DefaultClientResources.builder()
                .reconnectDelay(
                        Delay.exponential(
                                minDelay,
                                maxDelay,
                                2,
                                java.util.concurrent.TimeUnit.SECONDS
                        )
                )
                .build();
    }

    @Bean
    RedisConnectionFactory redisConnectionFactory(
            @Value("${spring.data.redis.host:localhost}") String host,
            @Value("${spring.data.redis.port:6379}") int port,
            @Value("${spring.data.redis.timeout:1s}") Duration commandTimeout,
            @Value("${spring.data.redis.connect-timeout:1s}") Duration connectTimeout,
            @Value("${spring.data.redis.lettuce.pool.max-active:8}") int maxActive,
            @Value("${spring.data.redis.lettuce.pool.max-idle:8}") int maxIdle,
            @Value("${spring.data.redis.lettuce.pool.min-idle:0}") int minIdle,
            @Value("${spring.data.redis.lettuce.pool.max-wait:500ms}") Duration maxWait,
            ClientResources clientResources
    ) {
        RedisStandaloneConfiguration standaloneConfiguration = new RedisStandaloneConfiguration(host, port);

        GenericObjectPoolConfig<?> poolConfig = new GenericObjectPoolConfig<>();
        poolConfig.setMaxTotal(maxActive);
        poolConfig.setMaxIdle(maxIdle);
        poolConfig.setMinIdle(minIdle);
        poolConfig.setMaxWait(maxWait);

        ClientOptions clientOptions = ClientOptions.builder()
                .autoReconnect(true)
                .disconnectedBehavior(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS)
                .socketOptions(SocketOptions.builder()
                        .connectTimeout(connectTimeout)
                        .build())
                .build();

        LettuceClientConfiguration clientConfiguration = LettucePoolingClientConfiguration.builder()
                .poolConfig(poolConfig)
                .clientOptions(clientOptions)
                .clientResources(clientResources)
                .commandTimeout(commandTimeout)
                .shutdownTimeout(Duration.ZERO)
                .build();

        LettuceConnectionFactory connectionFactory = new LettuceConnectionFactory(standaloneConfiguration, clientConfiguration);
        connectionFactory.setValidateConnection(false);
        return connectionFactory;
    }

    @Bean
    RedisTemplate<String, ProductResponse> productRedisTemplate(RedisConnectionFactory connectionFactory) {
        ObjectMapper mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        Jackson2JsonRedisSerializer<ProductResponse> valueSerializer =
                new Jackson2JsonRedisSerializer<>(mapper, ProductResponse.class);

        RedisTemplate<String, ProductResponse> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(valueSerializer);
        template.afterPropertiesSet();
        return template;
    }
}
