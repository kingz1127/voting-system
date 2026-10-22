package com.votingapp.notification.security;

import com.votingapp.common.constants.KafkaTopics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Enforces the security rule: notification-service must NEVER subscribe to
 * vote.cast or tally.updated. Those events carry individual vote data and
 * may not be handled by a service that logs to a database.
 *
 * The test scans every class in the service's own package for @KafkaListener
 * methods and fails if any subscribes to a forbidden topic.
 */
class TopicSubscriptionTest {

    private static final Set<String> FORBIDDEN_TOPICS = Set.of(
            KafkaTopics.VOTE_CAST,
            KafkaTopics.TALLY_UPDATED
    );

    @Test
    void noListenerSubscribesToVoteDataTopics() throws Exception {
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Component.class));
        Set<BeanDefinition> candidates =
                scanner.findCandidateComponents("com.votingapp.notification");

        for (BeanDefinition bd : candidates) {
            Class<?> clazz = Class.forName(bd.getBeanClassName());
            for (Method method : clazz.getDeclaredMethods()) {
                KafkaListener listener = method.getAnnotation(KafkaListener.class);
                if (listener == null) continue;
                List<String> topics = Arrays.asList(listener.topics());
                for (String forbidden : FORBIDDEN_TOPICS) {
                    assertTrue(!topics.contains(forbidden),
                            "SECURITY VIOLATION: " + clazz.getSimpleName()
                                    + "." + method.getName()
                                    + " subscribes to forbidden topic '" + forbidden + "'. "
                                    + "Notification-service must never consume vote data.");
                }
            }
        }
    }
}