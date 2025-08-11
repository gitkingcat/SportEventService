package com.sport.event_service.integration

import com.sport.event_service.model.EventStatus
import com.sport.event_service.model.SportEvent
import com.sport.event_service.model.SportEventDto
import com.sport.event_service.model.SportType
import com.sport.event_service.repository.EventRepository
import com.sport.event_service.service.SportEventService
import com.sport.event_service.service.SubscriptionService
import com.sport.event_service.service.exceptions.EventNotFoundException
import com.sport.event_service.service.exceptions.InvalidStatusTransitionException
import jakarta.annotation.Resource
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.ContextConfiguration
import org.springframework.test.context.TestPropertySource
import org.springframework.transaction.annotation.Transactional
import spock.lang.FailsWith
import spock.lang.Specification

import java.time.Instant
import java.time.temporal.ChronoUnit

@SpringBootTest
@TestPropertySource(locations = "classpath:application-test.properties")
@Transactional
@ContextConfiguration
class SportEventServiceIntegrationSpec extends Specification {

    private static final String EVENT_NAME = "EVENT_NAME"

    SportEventService sportEventService

    SubscriptionService subscriptionService

    @Resource
    EventRepository eventRepository

    void setup() {
        subscriptionService = new SubscriptionService()
        sportEventService = new SportEventService(eventRepository, subscriptionService)
        eventRepository.deleteAll()
    }

    void "should create event and return generated id"() {
        given:
        Date futureDate = Date.from(Instant.now().plus(2, ChronoUnit.HOURS))
        SportEventDto dto = new SportEventDto(EVENT_NAME, "football", "inactive", futureDate)

        when:
        Long eventId = sportEventService.createEvent(dto)

        then:
        eventId != null
        eventId > 0

        and:
        SportEvent savedEvent = eventRepository.findById(eventId).orElse(null)
        savedEvent != null
        savedEvent.name == EVENT_NAME
        savedEvent.sportType == SportType.FOOTBALL
        savedEvent.eventStatus == EventStatus.INACTIVE
        savedEvent.startDate == futureDate
    }

    void "should get all events when no filters provided"() {
        given:
        List<SportEvent> events = [
                createTestEvent(SportType.BASKETBALL, EventStatus.ACTIVE),
                createTestEvent(SportType.TENNIS, EventStatus.INACTIVE),
                createTestEvent(SportType.FOOTBALL, EventStatus.FINISHED)
        ]
        eventRepository.saveAll(events)

        when:
        List<SportEvent> result = sportEventService.getAllEvents(null, null)

        then:
        result.size() == 3
        result*.sportType.containsAll([SportType.BASKETBALL, SportType.TENNIS, SportType.FOOTBALL])
    }

    void "should filter events by status only"() {
        given:
        List<SportEvent> events = [
                createTestEvent(SportType.BASKETBALL, EventStatus.ACTIVE),
                createTestEvent(SportType.TENNIS, EventStatus.ACTIVE),
                createTestEvent(SportType.FOOTBALL, EventStatus.FINISHED)
        ]
        eventRepository.saveAll(events)

        when:
        List<SportEvent> result = sportEventService.getAllEvents(EventStatus.ACTIVE, null)

        then:
        result.size() == 2
        result.every { it.eventStatus == EventStatus.ACTIVE }
    }

    void "should filter events by sport type only"() {
        given:
        List<SportEvent> events = [
                createTestEvent(SportType.BASKETBALL, EventStatus.ACTIVE),
                createTestEvent(SportType.BASKETBALL, EventStatus.FINISHED),
                createTestEvent(SportType.FOOTBALL, EventStatus.ACTIVE)
        ]
        eventRepository.saveAll(events)

        when:
        List<SportEvent> result = sportEventService.getAllEvents(null, SportType.BASKETBALL)

        then:
        result.size() == 2
        result.every { it.sportType == SportType.BASKETBALL }
    }

    void "should filter events by both status and sport type"() {
        given:
        List<SportEvent> events = [
                createTestEvent(SportType.BASKETBALL, EventStatus.ACTIVE),
                createTestEvent(SportType.BASKETBALL, EventStatus.FINISHED),
                createTestEvent(SportType.FOOTBALL, EventStatus.ACTIVE),
                createTestEvent(SportType.FOOTBALL, EventStatus.FINISHED)
        ]
        eventRepository.saveAll(events)

        when:
        List<SportEvent> result = sportEventService.getAllEvents(EventStatus.ACTIVE, SportType.BASKETBALL)

        then:
        result.size() == 1
        result[0].sportType == SportType.BASKETBALL
        result[0].eventStatus == EventStatus.ACTIVE
    }

    void "should get event by id"() {
        given:
        SportEvent event = createTestEvent(SportType.HOCKEY, EventStatus.INACTIVE)
        SportEvent savedEvent = eventRepository.save(event)

        when:
        SportEvent result = sportEventService.getEventById(savedEvent.id)

        then:
        result.id == savedEvent.id
        result.sportType == SportType.HOCKEY
        result.eventStatus == EventStatus.INACTIVE
    }

    @FailsWith(value = EventNotFoundException, reason = "Event with id 123 not found")
    void "should throw exception when event not found by id"() {
        when:
        sportEventService.getEventById(123L)

        then:
        end - of - method
    }

    void "should successfully update event status from INACTIVE to ACTIVE"() {
        given:
        Date futureDate = Date.from(Instant.now().plus(1, ChronoUnit.HOURS))
        SportEvent event = createTestEvent(SportType.TENNIS, EventStatus.INACTIVE)
        event.startDate = futureDate
        SportEvent savedEvent = eventRepository.save(event)

        when:
        SportEvent updatedEvent = sportEventService.tryToUpdateEvent(savedEvent.id, EventStatus.ACTIVE)

        then:
        updatedEvent.eventStatus == EventStatus.ACTIVE

        and:
        SportEvent persistedEvent = eventRepository.findById(savedEvent.id).get()
        persistedEvent.eventStatus == EventStatus.ACTIVE
    }

    void "should successfully update event status from ACTIVE to FINISHED"() {
        given:
        SportEvent event = createTestEvent(SportType.CRICKET, EventStatus.ACTIVE)
        SportEvent savedEvent = eventRepository.save(event)

        when:
        SportEvent updatedEvent = sportEventService.tryToUpdateEvent(savedEvent.id, EventStatus.FINISHED)

        then:
        updatedEvent.eventStatus == EventStatus.FINISHED

        and:
        SportEvent persistedEvent = eventRepository.findById(savedEvent.id).get()
        persistedEvent.eventStatus == EventStatus.FINISHED
    }

    @FailsWith(value = InvalidStatusTransitionException, reason = "Status INACTIVE cannot be changed to ACTIVE")
    void "should reject invalid status transition from INACTIVE to ACTIVE with past start date"() {
        given:
        Date pastDate = Date.from(Instant.now().minus(1, ChronoUnit.HOURS))
        SportEvent event = createTestEvent(SportType.VOLLEYBALL, EventStatus.INACTIVE)
        event.startDate = pastDate
        SportEvent savedEvent = eventRepository.save(event)

        when:
        sportEventService.tryToUpdateEvent(savedEvent.id, EventStatus.ACTIVE)
        then:
        end - of - method
    }

    @FailsWith(value = InvalidStatusTransitionException, reason = "Status FINISHED cannot be changed to ACTIVE")
    void "should reject invalid status transition from FINISHED to ACTIVE"() {
        given:
        SportEvent event = createTestEvent(SportType.BASEBALL, EventStatus.FINISHED)
        SportEvent savedEvent = eventRepository.save(event)

        when:
        sportEventService.tryToUpdateEvent(savedEvent.id, EventStatus.ACTIVE)

        then:
        end - of - method
    }


    @FailsWith(value = InvalidStatusTransitionException, reason = "Status INACTIVE cannot be changed to FINISHED")
    void "should reject direct transition from INACTIVE to FINISHED"() {
        given:
        SportEvent event = createTestEvent(SportType.GOLF, EventStatus.INACTIVE)
        SportEvent savedEvent = eventRepository.save(event)

        when:
        sportEventService.tryToUpdateEvent(savedEvent.id, EventStatus.FINISHED)
        then:
        end - of - method
    }

    void "should handle all sport types correctly"() {
        given:
        List<SportEvent> events = []
        SportType.values().toList().forEach {
            events.add(createTestEvent(it, EventStatus.INACTIVE))
            events.add(createTestEvent(it, EventStatus.ACTIVE))
            events.add(createTestEvent(it, EventStatus.FINISHED))
        }
        eventRepository.saveAll(events)

        when:
        Map<SportType, List<SportEvent>> results = SportType.values().toList().collectEntries { sportType ->
            [sportType, sportEventService.getAllEvents(null, sportType)]
        }

        then:
        results.each { sportType, eventList ->
            assert eventList.size() == 3
            assert eventList.every { it.sportType == sportType }
            assert eventList.find { it.eventStatus == EventStatus.INACTIVE }
            assert eventList.find { it.eventStatus == EventStatus.ACTIVE }
            assert eventList.find { it.eventStatus == EventStatus.FINISHED }
        }
    }

    @FailsWith(value = EventNotFoundException, reason = "Event with id 123 not found")
    void "should throw exception when trying to update non-existent event"() {
        when:
        sportEventService.tryToUpdateEvent(123L, EventStatus.ACTIVE)
        then:
        end - of - method
    }

    private static SportEvent createTestEvent(SportType sportType, EventStatus eventStatus) {
        return SportEvent.builder()
                .name(EVENT_NAME)
                .sportType(sportType)
                .eventStatus(eventStatus)
                .startDate(new Date())
                .build()
    }
}