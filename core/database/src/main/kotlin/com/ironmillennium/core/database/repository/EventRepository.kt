package com.ironmillennium.core.database.repository

import com.ironmillennium.core.database.loader.EventJsonLoader
import com.ironmillennium.core.database.model.HistoricalEvent
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Event Repository providing high-speed querying and filtering of all 180 canonical events.
 * Supports turn-based, nation-unique, trigger-based, and conditional generic queries.
 */
class EventRepository {

    private val eventsById = ConcurrentHashMap<String, HistoricalEvent>()

    /**
     * Initializes repository by loading all events from the master directory.
     */
    fun loadFromDirectory(directory: File): Int {
        val loaded = EventJsonLoader.loadAllFromDirectory(directory)
        loadEvents(loaded)
        return eventsById.size
    }

    /**
     * Loads a pre-parsed list of events.
     */
    fun loadEvents(events: List<HistoricalEvent>) {
        eventsById.clear()
        for (event in events) {
            eventsById[event.id] = event
        }
    }

    fun getAllEvents(): List<HistoricalEvent> {
        return eventsById.values.toList()
    }

    fun getEventById(id: String): HistoricalEvent? {
        return eventsById[id]
    }

    fun getEventCount(): Int {
        return eventsById.size
    }

    /**
     * Retrieves all events matching a specific turn (year and month), optionally filtered by player nation.
     */
    fun getEventsForTurn(year: Int, month: Int, nationId: String? = null): List<HistoricalEvent> {
        return eventsById.values.filter { event ->
            val trigger = event.trigger
            trigger.year == year && trigger.month == month && (trigger.targetCountry == null || nationId == null || trigger.targetCountry.equals(nationId, ignoreCase = true))
        }
    }

    /**
     * Retrieves historical global events scheduled for a specific year and month.
     */
    fun getHistoricalEvents(year: Int, month: Int): List<HistoricalEvent> {
        return eventsById.values.filter { event ->
            event.trigger.year == year && event.trigger.month == month && event.trigger.targetCountry == null
        }
    }

    /**
     * Retrieves all 6 nation-unique events specifically targeted to a nation.
     */
    fun getNationUniqueEvents(nationId: String): List<HistoricalEvent> {
        return eventsById.values.filter { event ->
            event.trigger.targetCountry?.equals(nationId, ignoreCase = true) == true
        }
    }

    /**
     * Retrieves all 60 conditional generic events that trigger based on dynamic flags.
     */
    fun getConditionalGenericEvents(): List<HistoricalEvent> {
        return eventsById.values.filter { event ->
            event.trigger.year == null && event.trigger.month == null && event.trigger.targetCountry == null && !event.isFollowup
        }
    }

    /**
     * Retrieves events by category ("군사", "외교", "경제", "정치", "첩보", "사회", "기술").
     */
    fun getEventsByCategory(category: String): List<HistoricalEvent> {
        return eventsById.values.filter { event ->
            event.category.equals(category, ignoreCase = true)
        }
    }

    /**
     * Evaluates all events applicable to the current turn context:
     * - Fixed historical events matching (year, month)
     * - Nation unique events matching (year, month, nationId)
     * - Conditional generic events whose requiredFlags are satisfied by activeFlags.
     * Follow-up events (N3 aftermath) never match.
     */
    fun getEventsMatchingTriggers(
        year: Int,
        month: Int,
        nationId: String,
        activeFlags: Set<String>
    ): List<HistoricalEvent> {
        return eventsById.values.filter { event ->
            if (event.isFollowup) return@filter false
            val trigger = event.trigger

            // Case 1: Scheduled historical event
            val isScheduled = trigger.year == year && trigger.month == month &&
                    (trigger.targetCountry == null || trigger.targetCountry.equals(nationId, ignoreCase = true))

            // Case 2: Conditional generic event triggered by flags
            val isGenericFlagTriggered = trigger.year == null && trigger.month == null &&
                    trigger.requiredFlags.isNotEmpty() &&
                    activeFlags.containsAll(trigger.requiredFlags)

            isScheduled || isGenericFlagTriggered
        }
    }
}
