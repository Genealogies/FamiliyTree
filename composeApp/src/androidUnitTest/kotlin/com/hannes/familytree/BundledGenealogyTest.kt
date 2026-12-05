package com.hannes.familytree

import androidx.compose.ui.unit.Density
import com.hannes.familytree.members.GenealogyData
import com.hannes.familytree.members.treeGraph
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class BundledGenealogyTest {
    @Test
    fun importsAllWaghamMembersIntoEditableAndRenderableGenealogy() {
        val data = ScreenshotTest.data
        assertEquals(397, data.members.size)
        assertEquals(397, data.members.map { it.referenceId }.distinct().size)
        assertEquals("Achleitner Margaretha", data.members.first().displayName)
        assertEquals("1913", data.members.first().births.single().date)
        assertEquals("F", data.members.first().gender)
        assertTrue(data.members.any { it.displayName.contains("Kücher") })
        assertTrue(data.members.any { it.parents.isNotEmpty() })
        assertTrue(data.members.any { it.spouses.isNotEmpty() })
        assertTrue(data.members.all { member ->
            member.parents.all { family ->
                listOfNotNull(family.motherId, family.fatherId).all { id -> data.members.any { it.id == id } }
            }
        })
        assertEquals(data, GenealogyData.decode(GenealogyData.encode(data)))
        for (density in listOf(1f, 3f)) {
            val graph = data.treeGraph(data.trees.single(), Density(density))
            assertEquals(397, graph.persons.size)
            assertTrue(graph.unions.any { it.childrenIds.isNotEmpty() })
            assertTrue(graph.persons.values.all { it.x.isFinite() && it.y.isFinite() })
            val people = graph.persons.values.toList()
            people.forEachIndexed { index, person ->
                assertTrue("Overlapping cards for ${person.id} at density $density",
                    people.drop(index + 1).none { other ->
                        abs(person.x - other.x) < 120f * density &&
                            abs(person.y - other.y) < 70f * density
                    })
            }
        }
    }
}
