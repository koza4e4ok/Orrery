@file:OptIn(ExperimentalOrreryApi::class)

package me.kozakov.orrery.views

import kotlinx.datetime.DayOfWeek
import me.kozakov.orrery.ExperimentalOrreryApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Pins every `format="enum"` attribute of res/values/attrs.xml to its Kotlin enum: each XML
 * name/value pair must match exactly one entry and its explicit xmlValue, in both directions.
 */
class XmlEnumMappingTest {
    private val kotlinEnums: Map<String, Map<String, Int>> =
        mapOf(
            "orreryFirstDayOfWeek" to OrreryFirstDayOfWeek.entries.associate { it.name.xmlName() to it.xmlValue },
            "orrerySelectionMode" to OrrerySelectionMode.entries.associate { it.name.xmlName() to it.xmlValue },
            "orreryStylePreset" to OrreryStylePreset.entries.associate { it.name.xmlName() to it.xmlValue },
            "orreryDensity" to OrreryDensity.entries.associate { it.name.xmlName() to it.xmlValue },
            "orreryFieldStyle" to OrreryFieldStyle.entries.associate { it.name.xmlName() to it.xmlValue },
            "orreryImeAction" to OrreryImeAction.entries.associate { it.name.xmlName() to it.xmlValue },
        )

    @Test
    fun everyXmlEnumAttributeHasAKotlinEnum() {
        assertEquals(kotlinEnums.keys, xmlEnums().keys)
    }

    @Test
    fun everyXmlEnumEntryMatchesItsKotlinEntry() {
        val xml = xmlEnums()
        for ((attribute, entries) in kotlinEnums) {
            assertEquals(attribute, entries, xml.getValue(attribute))
        }
    }

    @Test
    fun xmlValuesAreUniquePerEnum() {
        for ((attribute, entries) in kotlinEnums) {
            assertEquals(attribute, entries.size, entries.values.toSet().size)
        }
    }

    @Test
    fun fixedFirstDayOfWeekMapsToTheSameWeekday() {
        val fixed = OrreryFirstDayOfWeek.entries - OrreryFirstDayOfWeek.Locale
        assertEquals(DayOfWeek.entries.size, fixed.size)
        for (entry in fixed) {
            val resolved = ViewConfig(firstDayOfWeek = entry).resolvedFirstDayOfWeek()
            assertEquals(entry.name.uppercase(), resolved.name)
        }
    }

    /** attribute name to (enum name to value), read from the module's attrs.xml. */
    private fun xmlEnums(): Map<String, Map<String, Int>> {
        val file =
            listOf(ATTRS_PATH, "orrery-views/$ATTRS_PATH").map(::File).firstOrNull { it.isFile }
                ?: error("$ATTRS_PATH not found from ${File(".").absolutePath}")
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val attrs = document.getElementsByTagName("attr")
        val result = mutableMapOf<String, Map<String, Int>>()
        for (i in 0 until attrs.length) {
            val attr = attrs.item(i) as Element
            if (attr.getAttribute("format") != "enum") continue
            val enums = attr.getElementsByTagName("enum")
            val entries = mutableMapOf<String, Int>()
            for (j in 0 until enums.length) {
                val entry = enums.item(j) as Element
                val previous = entries.put(entry.getAttribute("name"), entry.getAttribute("value").toInt())
                assertTrue("duplicate ${entry.getAttribute("name")} in ${attr.getAttribute("name")}", previous == null)
            }
            result[attr.getAttribute("name")] = entries
        }
        return result
    }

    private fun String.xmlName(): String = replaceFirstChar { it.lowercaseChar() }

    private companion object {
        const val ATTRS_PATH = "src/androidMain/res/values/attrs.xml"
    }
}
