package com.jogatina.app.data.smartthings

import com.jogatina.domain.TagEvent
import com.jogatina.domain.TagGesture
import com.jogatina.domain.TagId

data class DeviceReading(
    val switchOn: Boolean? = null,
    val buttonValue: String? = null,
    val buttonTimestamp: String? = null,
)

/** Um dispositivo do SmartThings associado a um acionamento de tag. */
data class DeviceSlot(val deviceId: String, val event: TagEvent)

data class Detection(val events: List<TagEvent>, val resetSwitch: Boolean)

/**
 * Converte leituras sucessivas dos dispositivos em acionamentos de tag.
 * - Interruptor virtual: cada transição para "on" é um acionamento; o app desliga o interruptor em seguida.
 * - Botão (`tag.tagButton` ou `button`): cada novo timestamp é um acionamento; "held" = segurar.
 * A primeira leitura de cada dispositivo só serve de referência (não dispara nada).
 */
class TriggerDetector(private val slots: List<DeviceSlot>) {
    private val last = mutableMapOf<String, DeviceReading>()

    val deviceIds: List<String> get() = slots.map { it.deviceId }.distinct()

    fun process(deviceId: String, reading: DeviceReading): Detection {
        val prev = last.put(deviceId, reading)
        val mine = slots.filter { it.deviceId == deviceId }
        val events = mutableListOf<TagEvent>()

        if (prev != null && reading.buttonTimestamp != null && reading.buttonTimestamp != prev.buttonTimestamp) {
            val gesture = gestureOf(reading.buttonValue)
            if (gesture != null) {
                // Prefere o slot cadastrado para esse gesto; senão usa a tag do primeiro slot.
                val slot = mine.firstOrNull { it.event.gesture == gesture } ?: mine.firstOrNull()
                if (slot != null) events += TagEvent(slot.event.tag, gesture)
            }
        }

        val switchOn = reading.switchOn == true
        if (switchOn && prev != null && prev.switchOn != true) {
            mine.firstOrNull()?.let { events += it.event }
        }
        return Detection(events, resetSwitch = switchOn)
    }

    companion object {
        fun gestureOf(value: String?): TagGesture? = when (value?.lowercase()) {
            null -> null
            "held", "hold", "pushed_long" -> TagGesture.HOLD
            "pushed", "pushed_1x", "push", "pressed", "down" -> TagGesture.CLICK
            else -> null // double / pushed_2x etc. são ignorados
        }

        fun slotsFrom(t1Click: String, t1Hold: String, t2Click: String, t2Hold: String): List<DeviceSlot> =
            listOfNotNull(
                t1Click.trim().takeIf { it.isNotEmpty() }?.let { DeviceSlot(it, TagEvent(TagId.TAG1, TagGesture.CLICK)) },
                t1Hold.trim().takeIf { it.isNotEmpty() }?.let { DeviceSlot(it, TagEvent(TagId.TAG1, TagGesture.HOLD)) },
                t2Click.trim().takeIf { it.isNotEmpty() }?.let { DeviceSlot(it, TagEvent(TagId.TAG2, TagGesture.CLICK)) },
                t2Hold.trim().takeIf { it.isNotEmpty() }?.let { DeviceSlot(it, TagEvent(TagId.TAG2, TagGesture.HOLD)) },
            )
    }
}
