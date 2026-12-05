package com.hannes.familytree.gedcom

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.hannes.familytree.members.FamilyGroup
import com.hannes.familytree.members.GenealogyData
import com.hannes.familytree.members.Member
import com.hannes.familytree.members.MemberEvent
import com.hannes.familytree.members.MemberName
import com.hannes.familytree.members.MemberNote
import com.hannes.familytree.members.ParentFamily
import com.hannes.familytree.members.SpouseFamily
import com.hannes.familytree.members.Tree
import com.hannes.familytree.members.treeGraph
import com.hannes.familytree.ui.tree.FamilyGraph
import com.hannes.familytree.ui.tree.LayoutEngine
import com.hannes.familytree.ui.tree.Person
import com.hannes.familytree.ui.tree.Union
import org.folg.gedcom.model.Gedcom
import org.folg.gedcom.model.EventFact
import org.folg.gedcom.model.GedcomTag
import org.folg.gedcom.model.Name
import org.folg.gedcom.parser.ModelParser

object GedcomImporter {
    fun importGenealogy(content: String, familyName: String): GenealogyData {
        val gedcom = requireNotNull(ModelParser().parseGedcom(content.lineSequence())) {
            "Could not parse GEDCOM data"
        }
        val people = gedcom.getPeople()
        require(people.isNotEmpty()) { "GEDCOM contains no people" }
        val ids = people.mapIndexed { index, person ->
            requireNotNull(person.id) { "GEDCOM person has no reference ID" } to index + 1
        }.toMap()
        require(ids.size == people.size) { "Duplicate GEDCOM person IDs" }
        val rootId = rootReference(gedcom)?.let {
            requireNotNull(ids[it]) { "GEDCOM root references a missing person" }
        }
        val families = gedcom.getFamilies()
        val members = people.map { person ->
            val referenceId = requireNotNull(person.id)
            val id = ids.getValue(referenceId)
            val facts = person.getEventsFacts()
            val parentFamilies = families.filter { family ->
                family.getChildRefs().any { it?.ref == person.id } ||
                    person.parentFamilyRefs.any { it?.ref == family.id }
            }
            val spouseFamilies = families.filter { family ->
                (family._husbandRefs.orEmpty() + family._wifeRefs.orEmpty())
                    .any { it?.ref == person.id } ||
                    person.spouseFamilyRefs.any { it?.ref == family.id }
            }
            Member(
                id = id,
                referenceId = referenceId,
                name = person.getNames().firstOrNull()?.toMemberName() ?: MemberName(),
                gender = facts.firstOrNull { it.tag == "SEX" }?.value.orEmpty(),
                births = facts.filter { it.tag == "BIRT" }.map { it.toMemberEvent() },
                deaths = facts.filter { it.tag == "DEAT" }.map { it.toMemberEvent() },
                events = facts.filter { it.tag !in setOf("SEX", "BIRT", "DEAT") }
                    .map { it.toMemberEvent() },
                parents = parentFamilies.map { family ->
                    ParentFamily(
                        motherId = family._wifeRefs.orEmpty().firstNotNullOfOrNull { ids[it?.ref] },
                        fatherId = family._husbandRefs.orEmpty().firstNotNullOfOrNull { ids[it?.ref] },
                        pedigree = person.parentFamilyRefs.firstOrNull { it?.ref == family.id }
                            ?.relationshipType.orEmpty()
                    )
                },
                spouses = spouseFamilies.flatMapIndexed { index, family ->
                    (family._husbandRefs.orEmpty() + family._wifeRefs.orEmpty())
                        .mapNotNull { ids[it?.ref] }.filter { it != id }.distinct()
                        .map { SpouseFamily(it, index.toString(), family.getEventsFacts().map { event ->
                            event.toMemberEvent()
                        }) }
                }.distinctBy { it.spouseId },
                phones = listOfNotNull(person.phone?.takeIf { it.isNotBlank() }),
                emails = listOfNotNull(person.email?.takeIf { it.isNotBlank() }),
                notes = person.getAllNotes(gedcom).map { MemberNote(it.value.orEmpty()) },
                familyGroupIds = listOf(1)
            )
        }
        return GenealogyData(
            members = members,
            groups = listOf(FamilyGroup(1, familyName, defaultTreeId = 1)),
            trees = listOf(Tree(1, "$familyName Tree", familyGroupId = 1, rootId = rootId))
        ).let { it.saveGroup(it.groups.single()) }
    }

    private fun Name.toMemberName() = MemberName(
        fullName = displayValue.replace("/", " ").trim().replace(Regex("\\s+"), " "),
        prefix = prefix.orEmpty(),
        suffix = suffix.orEmpty(),
        givenName = given.orEmpty(),
        nickname = nickname.orEmpty(),
        surnamePrefix = surnamePrefix.orEmpty(),
        surname = surname.orEmpty()
    )

    private fun EventFact.toMemberEvent() = MemberEvent(
        tag = tag.orEmpty(),
        asserted = value == "Y",
        type = type.orEmpty(),
        date = date.orEmpty(),
        place = place.orEmpty()
    )

    private fun rootReference(gedcom: Gedcom): String? {
        val headerTags = (gedcom.header?.getExtension(ModelParser.MORE_TAGS_EXTENSION_KEY) as? List<*>)
            .orEmpty().filterIsInstance<GedcomTag>()
        val rootTags = headerTags.filter { it.tag.equals("_GT_ROOT", ignoreCase = true) }
        require(rootTags.size <= 1) { "Duplicate GEDCOM root references" }
        return rootTags.singleOrNull()?.let { tag ->
            require(!tag.ref.isNullOrEmpty() && tag.value.isNullOrBlank()) {
                "Invalid GEDCOM root reference"
            }
            tag.ref
        }
    }

    /** Parses GEDCOM [content] into a laid-out [FamilyGraph], or null if it has no data. */
    fun import(content: String, density: Density): FamilyGraph? {
        val gedcom = ModelParser().parseGedcom(content.lineSequence()) ?: return null
        if (rootReference(gedcom) != null) {
            val data = importGenealogy(content, "Imported")
            return data.treeGraph(data.trees.single(), density)
        }
        val graph = mapToFamilyGraph(gedcom)
        if (graph.persons.isEmpty()) return null
        LayoutEngine.calculateLayout(
            graph,
            xSpacing = with(density) { 150.dp.toPx() },
            ySpacing = with(density) { 160.dp.toPx() },
            nodeWidth = with(density) { 120.dp.toPx() },
            nodeHeight = with(density) { 70.dp.toPx() }
        )
        return graph
    }

    fun mapToFamilyGraph(gedcom: Gedcom): FamilyGraph {
        val persons = mutableMapOf<String, Person>()
        val unions = mutableListOf<Union>()

        gedcom.getPeople().forEach { person ->
            val id = person.id ?: return@forEach
            val name = person.getNames().firstOrNull()
                ?.let {
                    val parts = "${it.given ?: ""} ${it.surname ?: ""}".trim()
                    parts.ifEmpty { it.value.orEmpty().replace("/", " ").trim().replace(Regex("\\s+"), " ") }
                }
                ?.takeIf { it.isNotEmpty() } ?: "Unknown"
            val birthYear = person.getEventsFacts().find { it.tag == "BIRT" }?.date
                ?.let { Regex("\\d{4}").find(it)?.value?.toInt() }
            persons[id] = Person(id = id, name = name, birthYear = birthYear)
        }

        gedcom.getFamilies().forEach { family ->
            val id = family.id ?: return@forEach
            val spouseIds = (family._husbandRefs.orEmpty() + family._wifeRefs.orEmpty())
                .mapNotNull { it?.ref }.filter { it in persons }
            val childrenIds = family._childRefs.orEmpty().mapNotNull { it?.ref }.filter { it in persons }
            unions.add(Union(id = id, spouseIds = spouseIds, childrenIds = childrenIds))

            spouseIds.forEach { spouseId ->
                val person = persons.getValue(spouseId)
                spouseIds.filter { it != spouseId && it !in person.spouseIds }.forEach { person.spouseIds.add(it) }
                childrenIds.filter { it !in person.childrenIds }.forEach { person.childrenIds.add(it) }
            }
        }
        return FamilyGraph(persons, unions)
    }
}
