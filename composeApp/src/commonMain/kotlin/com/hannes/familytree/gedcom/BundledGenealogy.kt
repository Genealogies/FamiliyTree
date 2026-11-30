package com.hannes.familytree.gedcom

import com.hannes.familytree.members.GenealogyData
import com.hannes.familytree.resources.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi

object BundledGenealogy {
    const val FILE_NAME = "wagham-35.ged"
    const val FAMILY_NAME = "Wagham"

    @OptIn(ExperimentalResourceApi::class)
    suspend fun load(): GenealogyData =
        GedcomImporter.importGenealogy(
            Res.readBytes("files/$FILE_NAME").decodeToString(),
            FAMILY_NAME
        )
}
