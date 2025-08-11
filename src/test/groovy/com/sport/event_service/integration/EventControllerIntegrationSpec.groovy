package com.sport.event_service.integration

import com.fasterxml.jackson.databind.ObjectMapper
import com.sport.event_service.model.EventStatus
import com.sport.event_service.model.SportEvent
import com.sport.event_service.model.SportEventDto
import com.sport.event_service.model.SportType
import com.sport.event_service.repository.EventRepository
import jakarta.annotation.Resource
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.test.context.ContextConfiguration
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.ResultActions
import spock.lang.Specification

import java.time.Instant
import java.time.temporal.ChronoUnit

import static org.hamcrest.Matchers.containsInAnyOrder
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*

@SpringBootTest
@AutoConfigureMockMvc
@ContextConfiguration
class EventControllerIntegrationSpec extends Specification {

    private static final String EVENT_NAME = "EVENT_NAME"

    @Resource
    MockMvc mockMvc

    @Resource
    EventRepository eventRepository

    ObjectMapper objectMapper = new ObjectMapper()

    void setup() {
        eventRepository.deleteAll()
    }

    void "should create a new sport event"() {
        given:
        Date futureDate = Date.from(Instant.now().plus(1, ChronoUnit.DAYS))
        SportEventDto sportEventDto = new SportEventDto(EVENT_NAME, "football", "INACTIVE", futureDate)
        String jsonContent = objectMapper.writeValueAsString(sportEventDto)

        when:
        ResultActions result = mockMvc.perform(post("/events/create")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonContent))

        then:
        result.andExpect(status().isOk())
                .andExpect(content().string("1"))

        and:
        eventRepository.count() == 1
        def savedEvent = eventRepository.findAll().get(0)
        savedEvent.sportType == SportType.FOOTBALL
        savedEvent.eventStatus == EventStatus.INACTIVE
    }

    void "should retrieve all events without filters"() {
        given:
        SportEvent event1 = SportEvent.builder()
                .name(EVENT_NAME)
                .sportType(SportType.FOOTBALL)
                .eventStatus(EventStatus.ACTIVE)
                .startDate(new Date())
                .build()
        SportEvent event2 = SportEvent.builder()
                .name(EVENT_NAME)
                .sportType(SportType.BASKETBALL)
                .eventStatus(EventStatus.INACTIVE)
                .startDate(new Date())
                .build()

        eventRepository.saveAll([event1, event2])

        when:
        ResultActions result = mockMvc.perform(get("/events"))

        then:
        result.andExpect(status().isOk())
                .andExpect(jsonPath('$.length()').value(2))
                .andExpect(jsonPath('$[*].sportType', containsInAnyOrder("FOOTBALL", "BASKETBALL")))
                .andExpect(jsonPath('$[*].eventStatus', containsInAnyOrder("ACTIVE", "INACTIVE")))
    }

    void "should retrieve events filtered by status and sport type"() {
        given:
        SportEvent activeFootballEvent = SportEvent.builder()
                .name(EVENT_NAME)
                .sportType(SportType.FOOTBALL)
                .eventStatus(EventStatus.ACTIVE)
                .startDate(new Date())
                .build()
        SportEvent inactiveFootballEvent = SportEvent.builder()
                .name(EVENT_NAME)
                .sportType(SportType.FOOTBALL)
                .eventStatus(EventStatus.INACTIVE)
                .startDate(new Date())
                .build()
        SportEvent activeBasketballEvent = SportEvent.builder()
                .name(EVENT_NAME)
                .sportType(SportType.BASKETBALL)
                .eventStatus(EventStatus.ACTIVE)
                .startDate(new Date())
                .build()

        eventRepository.saveAll([activeFootballEvent, inactiveFootballEvent, activeBasketballEvent])

        when:
        ResultActions result = mockMvc.perform(get("/events")
                .param("status", "ACTIVE")
                .param("sport", "FOOTBALL"))

        then:
        result.andExpect(status().isOk())
                .andExpect(jsonPath('$.length()').value(1))
                .andExpect(jsonPath('$[0].sportType').value('FOOTBALL'))
                .andExpect(jsonPath('$[0].eventStatus').value('ACTIVE'))
    }

    void "should retrieve specific event by id"() {
        given:
        SportEvent event = SportEvent.builder()
                .name(EVENT_NAME)
                .sportType(SportType.TENNIS)
                .eventStatus(EventStatus.FINISHED)
                .startDate(new Date())
                .build()
        SportEvent savedEvent = eventRepository.save(event)

        when:
        ResultActions result = mockMvc.perform(get("/events/{id}", savedEvent.id))

        then:
        result.andExpect(status().isOk())
                .andExpect(jsonPath('$.id').value(savedEvent.id))
                .andExpect(jsonPath('$.sportType').value('TENNIS'))
                .andExpect(jsonPath('$.eventStatus').value('FINISHED'))
    }

    void "should return 500 when event not found by id"() {
        when:
        MvcResult result = mockMvc
                .perform(get("/events/{id}", 124L))
                .andReturn()
        then:
        result.response.status == 404
        result.response.contentAsString.contains("Event with id 124 not found")
    }

    void "should successfully update event status from INACTIVE to ACTIVE"() {
        given:
        Date futureDate = Date.from(Instant.now().plus(1, ChronoUnit.DAYS))
        SportEvent event = SportEvent.builder()
                .name(EVENT_NAME)
                .sportType(SportType.HOCKEY)
                .eventStatus(EventStatus.INACTIVE)
                .startDate(futureDate)
                .build()
        SportEvent savedEvent = eventRepository.save(event)

        when:
        ResultActions result = mockMvc.perform(post("/events/{id}/{request}", savedEvent.id, EventStatus.ACTIVE)
                .contentType(MediaType.APPLICATION_JSON))
        then:
        result.andExpect(status().isOk())
                .andExpect(jsonPath('$.eventStatus').value('ACTIVE'))

        and:
        SportEvent updatedEvent = eventRepository.findById(savedEvent.id).get()
        updatedEvent.eventStatus == EventStatus.ACTIVE
    }

    void "should successfully update event status from ACTIVE to FINISHED"() {
        given:
        SportEvent event = SportEvent.builder()
                .name(EVENT_NAME)
                .sportType(SportType.CRICKET)
                .eventStatus(EventStatus.ACTIVE)
                .startDate(new Date())
                .build()
        SportEvent savedEvent = eventRepository.save(event)

        when:
        ResultActions result = mockMvc.perform(post("/events/{id}/{request}", savedEvent.id, EventStatus.FINISHED)
                .contentType(MediaType.APPLICATION_JSON)
                .content('"FINISHED"'))

        then:
        result.andExpect(status().isOk())
                .andExpect(jsonPath('$.eventStatus').value('FINISHED'))
    }


    void "should reject invalid status transitions"() {
        given:
        Date pastDate = Date.from(Instant.now().minus(1, ChronoUnit.DAYS))
        SportEvent event = SportEvent.builder()
                .name(EVENT_NAME)
                .sportType(SportType.VOLLEYBALL)
                .eventStatus(EventStatus.INACTIVE)
                .startDate(pastDate)
                .build()
        SportEvent savedEvent = eventRepository.save(event)

        when:
        ResultActions result = mockMvc.perform(post("/events/{id}/{request}", savedEvent.id, EventStatus.ACTIVE)
                .contentType(MediaType.APPLICATION_JSON))

        then:
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath('$.message').value('Status INACTIVE cannot be changed to ACTIVE'))
                .andExpect(jsonPath('$.status').value(400))
    }

    void "should handle Server-Sent Events subscription endpoint"() {
        when:
        ResultActions result = mockMvc.perform(get("/events/subscribe")
                .accept(MediaType.TEXT_EVENT_STREAM))

        then:
        result.andExpect(status().isOk())
    }

    void "should handle different sport types"() {
        given:
        List<SportType> sportTypes = [
                SportType.FOOTBALL, SportType.HOCKEY, SportType.CRICKET,
                SportType.BASKETBALL, SportType.TENNIS, SportType.FIELD_HOCKEY,
                SportType.VOLLEYBALL, SportType.TABLE_TENNIS, SportType.BASEBALL, SportType.GOLF
        ]

        List<SportEvent> events = sportTypes.collect { sportType ->
            SportEvent.builder()
                    .name(EVENT_NAME)
                    .sportType(sportType)
                    .eventStatus(EventStatus.INACTIVE)
                    .startDate(new Date())
                    .build()
        }

        eventRepository.saveAll(events)

        when:
        ResultActions result = mockMvc.perform(get("/events")
                .param("sport", "TENNIS")
                .param("status", "INACTIVE"))

        then:
        result.andExpect(status().isOk())
                .andExpect(jsonPath('$.length()').value(1))
                .andExpect(jsonPath('$[0].sportType').value('TENNIS'))
    }
}