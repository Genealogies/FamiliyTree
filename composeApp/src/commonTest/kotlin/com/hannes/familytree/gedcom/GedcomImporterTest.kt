package com.hannes.familytree.gedcom

import androidx.compose.ui.unit.Density
import org.folg.gedcom.parser.ModelParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GedcomImporterTest {
    private val sample = """
        0 HEAD
        1 GEDC
        2 VERS 5.5.1
        0 @I1@ INDI
        1 NAME John /Doe/
        1 BIRT
        2 DATE 12 MAR 1950
        0 @I2@ INDI
        1 NAME Mary /Doe/
        0 @I3@ INDI
        1 NAME Kid /Doe/
        0 @F1@ FAM
        1 HUSB @I1@
        1 WIFE @I2@
        1 CHIL @I3@
        0 TRLR
    """.trimIndent()

    @Test
    fun mapsPeopleAndFamilies() {
        val gedcom = assertNotNull(ModelParser().parseGedcom(sample.lineSequence()))
        val graph = GedcomImporter.mapToFamilyGraph(gedcom)
        assertEquals(3, graph.persons.size)
        assertEquals("John Doe", graph.persons["I1"]?.name)
        assertEquals(1950, graph.persons["I1"]?.birthYear)
        assertEquals(listOf("I3"), graph.persons["I2"]?.childrenIds?.toList())
        assertEquals(listOf("I1", "I2"), graph.unions.first().spouseIds)
    }

    @Test
    fun importsAndLaysOutGedcomContent() {
        val graph = assertNotNull(GedcomImporter.import(sample, Density(1f)))
        assertEquals(3, graph.persons.size)
        assertEquals("Mary Doe", graph.persons["I2"]?.name)
        assertTrue(graph.width > 0f && graph.height > 0f)
        assertTrue(graph.persons.values.all { it.x.isFinite() && it.y.isFinite() })
    }

    @Test
    fun importsEditableMembersAndFamilyRelationships() {
        val data = GedcomImporter.importGenealogy(sample, "Doe")
        data.validate()
        assertEquals(3, data.members.size)
        val john = data.members.first { it.referenceId == "I1" }
        val mary = data.members.first { it.referenceId == "I2" }
        val child = data.members.first { it.referenceId == "I3" }
        assertEquals("John Doe", john.displayName)
        assertEquals("12 MAR 1950", john.births.single().date)
        assertEquals(mary.id, john.spouses.single().spouseId)
        assertEquals(john.id, mary.spouses.single().spouseId)
        assertEquals(john.id, child.parents.single().fatherId)
        assertEquals(mary.id, child.parents.single().motherId)
        assertTrue(data.members.all { it.familyGroupIds == listOf(data.groups.single().id) })
        assertEquals(data.trees.single().id, data.groups.single().defaultTreeId)
        assertEquals("Doe Tree", data.trees.single().title)
        assertNull(data.trees.single().rootId)
    }

    @Test
    fun importsRootByGedcomReferenceInsteadOfLocalId() {
        val content = sample.replace("@I3@", "@I900@")
            .replace("0 HEAD", "0 HEAD\n1 _GT_ROOT @I900@")
            .replace("0 TRLR", "0 @I4@ INDI\n1 NAME Other /Person/\n0 TRLR")
        val data = GedcomImporter.importGenealogy(content, "Doe")
        assertEquals(data.members.first { it.referenceId == "I900" }.id, data.trees.single().rootId)
        val graph = assertNotNull(GedcomImporter.import(content, Density(1f)))
        assertEquals(setOf("1", "2", "3"), graph.persons.keys)
    }

    @Test
    fun rejectsInvalidOrMissingRootReferences() {
        for (root in listOf(
            "1 _GT_ROOT @I999@",
            "1 _GT_ROOT invalid",
            "1 _GT_ROOT",
            "1 _GT_ROOT @I1@\n1 _GT_ROOT @I2@"
        )) {
            assertFailsWith<IllegalArgumentException>(root) {
                GedcomImporter.importGenealogy(sample.replace("0 HEAD", "0 HEAD\n$root"), "Doe")
            }
            assertFailsWith<IllegalArgumentException>(root) {
                GedcomImporter.import(sample.replace("0 HEAD", "0 HEAD\n$root"), Density(1f))
            }
        }
    }

    @Test
    fun editableImportRejectsEmptyGenealogy() {
        assertFailsWith<IllegalArgumentException> {
            GedcomImporter.importGenealogy("0 HEAD\n0 TRLR", "Empty")
        }
    }

    @Test
    fun rejectsFilesWithoutPeople() {
        assertNull(GedcomImporter.import("0 HEAD\n0 TRLR", Density(1f)))
    }

    @Test
    fun reportsMalformedContent() {
        for (content in listOf("", "not a GEDCOM file")) {
            assertFailsWith<RuntimeException> {
                GedcomImporter.import(content, Density(1f))
            }
        }
    }
}
