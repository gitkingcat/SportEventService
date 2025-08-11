package com.sport.event_service.integration

import com.sport.event_service.model.EventStatus
import com.sport.event_service.model.SportEvent
import com.sport.event_service.model.SportType
import com.sport.event_service.service.SubscriptionService
import org.springframework.http.codec.ServerSentEvent
import org.springframework.test.context.ContextConfiguration
import org.springframework.test.context.TestPropertySource
import reactor.core.publisher.Flux
import reactor.test.StepVerifier
import spock.lang.Specification

import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit

@TestPropertySource(locations = "classpath:application-test.properties")
@ContextConfiguration
class SubscriptionServiceIntegrationSpec extends Specification {

    SubscriptionService subscriptionService

    void setup() {
        subscriptionService = new SubscriptionService()
    }

    void "should create subscription flux"() {
        when:
        Flux<ServerSentEvent<String>> subscription = subscriptionService.subscribe()

        then:
        subscription != null
    }

    void "should emit events to subscribers"() {
        given:
        SportEvent event = SportEvent.builder()
                .sportType(SportType.FOOTBALL)
                .eventStatus(EventStatus.ACTIVE)
                .startDate(new Date())
                .build()

        when:
        Flux<ServerSentEvent<String>> subscription = subscriptionService.subscribe()

        then:
        StepVerifier.create(subscription)
                .then(() -> subscriptionService.notifySubscribers(event))
                .expectNextMatches { ServerSentEvent<String> sse ->
                    sse.event() == "sport-event-update" &&
                            sse.data().contains("FOOTBALL") &&
                            sse.data().contains("ACTIVE")
                }
                .thenCancel()
                .verify(Duration.ofSeconds(2))
    }

    void "should emit multiple events in sequence"() {
        given:
        SportEvent event1 = SportEvent.builder()
                .sportType(SportType.FOOTBALL)
                .eventStatus(EventStatus.ACTIVE)
                .build()

        SportEvent event2 = SportEvent.builder()
                .sportType(SportType.BASKETBALL)
                .eventStatus(EventStatus.INACTIVE)
                .build()

        SportEvent event3 = SportEvent.builder()
                .sportType(SportType.TENNIS)
                .eventStatus(EventStatus.FINISHED)
                .build()

        when:
        Flux<ServerSentEvent<String>> subscription = subscriptionService.subscribe()

        then:
        StepVerifier.create(subscription)
                .then(() -> {
                    subscriptionService.notifySubscribers(event1)
                    subscriptionService.notifySubscribers(event2)
                    subscriptionService.notifySubscribers(event3)
                })
                .expectNextMatches { it.data().contains("FOOTBALL") }
                .expectNextMatches { it.data().contains("BASKETBALL") }
                .expectNextMatches { it.data().contains("TENNIS") }
                .thenCancel()
                .verify(Duration.ofSeconds(3))
    }

    void "should handle multiple subscribers"() {
        given:
        SportEvent event = SportEvent.builder()
                .sportType(SportType.FOOTBALL)
                .eventStatus(EventStatus.ACTIVE)
                .build()

        when:
        Flux<ServerSentEvent<String>> subscription1 = subscriptionService.subscribe()
        Flux<ServerSentEvent<String>> subscription2 = subscriptionService.subscribe()

        then:
        StepVerifier.create(subscription1)
                .then(() -> subscriptionService.notifySubscribers(event))
                .expectNextMatches { it.data().contains("FOOTBALL") }
                .thenCancel()
                .verify(Duration.ofSeconds(2))

        StepVerifier.create(subscription2)
                .then(() -> subscriptionService.notifySubscribers(event))
                .expectNextMatches { it.data().contains("FOOTBALL") }
                .thenCancel()
                .verify(Duration.ofSeconds(2))
    }

    void "should replay latest event to new subscribers"() {
        given:
        SportEvent event1 = SportEvent.builder()
                .sportType(SportType.FOOTBALL)
                .eventStatus(EventStatus.ACTIVE)
                .build()

        SportEvent event2 = SportEvent.builder()
                .sportType(SportType.BASKETBALL)
                .eventStatus(EventStatus.INACTIVE)
                .build()

        when:
        subscriptionService.notifySubscribers(event1)
        subscriptionService.notifySubscribers(event2)

        and:
        Flux<ServerSentEvent<String>> subscription = subscriptionService.subscribe()

        then:
        StepVerifier.create(subscription)
                .expectNextMatches { it.data().contains("BASKETBALL") }
                .thenCancel()
                .verify(Duration.ofSeconds(2))
    }

    void "should handle events with different sport types"() {
        given:
        List<SportEvent> events = SportType.values().collect { sportType ->
            SportEvent.builder()
                    .sportType(sportType)
                    .eventStatus(EventStatus.ACTIVE)
                    .build()
        }

        when:
        Flux<ServerSentEvent<String>> subscription = subscriptionService.subscribe()

        then:
        StepVerifier.Step<ServerSentEvent<String>> verifier = StepVerifier.create(subscription)
                .then(() -> events.forEach { subscriptionService.notifySubscribers(it) })

        events.forEach { event ->
            verifier.expectNextMatches { sse ->
                sse.data().contains(event.sportType.toString())
            }
        }

        verifier.thenCancel().verify(Duration.ofSeconds(5))
    }

    void "should create event with correct structure"() {
        given:
        Date eventDate = Date.from(Instant.now().plus(1, ChronoUnit.HOURS))
        SportEvent event = SportEvent.builder()
                .sportType(SportType.FOOTBALL)
                .eventStatus(EventStatus.ACTIVE)
                .startDate(eventDate)
                .build()

        when:
        Flux<ServerSentEvent<String>> subscription = subscriptionService.subscribe()

        then:
        StepVerifier.create(subscription)
                .then(() -> subscriptionService.notifySubscribers(event))
                .expectNextMatches { ServerSentEvent<String> sse ->
                    sse.event() == "sport-event-update" &&
                            sse.data() != null &&
                            sse.data().contains("FOOTBALL") &&
                            sse.data().contains("ACTIVE")
                }
                .thenCancel()
                .verify(Duration.ofSeconds(2))
    }

    void "should handle null event gracefully"() {
        when:
        subscriptionService.notifySubscribers(null)
        Flux<ServerSentEvent<String>> subscription = subscriptionService.subscribe()

        then:
        StepVerifier.create(subscription)
                .expectNextMatches { it.data() == "null" }
                .thenCancel()
                .verify(Duration.ofSeconds(2))
    }

    void "should not block when no subscribers are present"() {
        given:
        SportEvent event = SportEvent.builder()
                .sportType(SportType.FOOTBALL)
                .eventStatus(EventStatus.ACTIVE)
                .build()

        when:
        subscriptionService.notifySubscribers(event)

        then:
        noExceptionThrown()
    }
}