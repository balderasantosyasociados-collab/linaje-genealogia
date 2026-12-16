package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        PersonEntity::class,
        FamilyEntity::class,
        FamilyChildEntity::class,
        EventEntity::class,
        SourceEntity::class,
        AuditLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class LinajeDatabase : RoomDatabase() {
    abstract fun genealogyDao(): GenealogyDao

    companion object {
        @Volatile
        private var INSTANCE: LinajeDatabase? = null

        fun getInstance(context: Context): LinajeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LinajeDatabase::class.java,
                    "linaje_genealogy.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

object StarterTreeSeeder {
    fun buildStarterData(): StarterBundle {
        val persons = listOf(
            PersonEntity(
                id = "p_1",
                gedcomXref = "@I1@",
                givenNames = "Mateo Antonio",
                surnames = "Baldera",
                sex = SexType.MALE.name,
                isLiving = false,
                privacyLevel = PrivacyLevel.PUBLIC.name,
                birthDateDisplay = "1888",
                birthYear = 1888,
                isBirthApprox = true,
                birthPlace = "Sevilla, Andalucía, España",
                deathDateDisplay = "12 Nov 1961",
                deathYear = 1961,
                deathPlace = "Santiago de los Caballeros, República Dominicana",
                nationality = "Española / Dominicana",
                currentAddress = "Calle Del Sol #48 (Histórico)",
                residenceLocation = "Santiago de los Caballeros, RD",
                biography = "Patriarca migrante desde Andalucía hacia el Caribe a principios del siglo XX.",
                treeOrigin = "Linaje Baldera Santos"
            ),
            PersonEntity(
                id = "p_2",
                gedcomXref = "@I2@",
                givenNames = "Isabel María",
                surnames = "Mendoza",
                sex = SexType.FEMALE.name,
                isLiving = false,
                privacyLevel = PrivacyLevel.PUBLIC.name,
                birthDateDisplay = "14 Mar 1894",
                birthYear = 1894,
                birthPlace = "La Vega, República Dominicana",
                deathDateDisplay = "03 Ago 1972",
                deathYear = 1972,
                deathPlace = "Santiago de los Caballeros, República Dominicana",
                nationality = "Dominicana",
                residenceLocation = "La Vega / Santiago, RD",
                biography = "Maestra normalista y cronista de las tradiciones familiares del Cibao.",
                treeOrigin = "Linaje Baldera Santos"
            ),
            PersonEntity(
                id = "p_3",
                gedcomXref = "@I3@",
                givenNames = "Rafael Ernesto",
                surnames = "Santos",
                sex = SexType.MALE.name,
                isLiving = false,
                privacyLevel = PrivacyLevel.PUBLIC.name,
                birthDateDisplay = "1892",
                birthYear = 1892,
                isBirthApprox = true,
                birthPlace = "Santa Cruz de Tenerife, Canarias, España",
                deathDateDisplay = "1958",
                deathYear = 1958,
                deathPlace = "Santo Domingo, República Dominicana",
                nationality = "Española / Dominicana",
                currentAddress = "Calle El Conde #104",
                residenceLocation = "Zona Colonial, Santo Domingo, RD",
                biography = "Comerciante marítimo establecido en Santo Domingo tras su travesía atlántica.",
                treeOrigin = "Linaje Baldera Santos"
            ),
            PersonEntity(
                id = "p_4",
                gedcomXref = "@I4@",
                givenNames = "Clara Luz",
                surnames = "De León",
                sex = SexType.FEMALE.name,
                isLiving = false,
                privacyLevel = PrivacyLevel.PUBLIC.name,
                birthDateDisplay = "22 Jun 1899",
                birthYear = 1899,
                birthPlace = "San Cristóbal, República Dominicana",
                deathDateDisplay = "1981",
                deathYear = 1981,
                deathPlace = "Santo Domingo, República Dominicana",
                nationality = "Dominicana",
                residenceLocation = "Santo Domingo, RD",
                biography = "Conservó actas parroquiales y correspondencia de tres generaciones.",
                treeOrigin = "Linaje Baldera Santos"
            ),
            PersonEntity(
                id = "p_5",
                gedcomXref = "@I5@",
                givenNames = "José Alejandro",
                surnames = "Baldera Mendoza",
                sex = SexType.MALE.name,
                isLiving = false,
                privacyLevel = PrivacyLevel.PUBLIC.name,
                birthDateDisplay = "09 Abr 1921",
                birthYear = 1921,
                birthPlace = "Santiago de los Caballeros, República Dominicana",
                deathDateDisplay = "18 Ene 1998",
                deathYear = 1998,
                deathPlace = "Santo Domingo, República Dominicana",
                nationality = "Dominicana",
                currentAddress = "Av. Independencia #215",
                residenceLocation = "Santo Domingo, RD",
                biography = "Agrónomo e historiador local. Primer matrimonio con Carmen Santos; segunda unión en 1966 con Mercedes Peña.",
                treeOrigin = "Linaje Baldera Santos"
            ),
            PersonEntity(
                id = "p_6",
                gedcomXref = "@I6@",
                givenNames = "Carmen Rosa",
                surnames = "Santos De León",
                sex = SexType.FEMALE.name,
                isLiving = false,
                privacyLevel = PrivacyLevel.PUBLIC.name,
                birthDateDisplay = "15 Sep 1926",
                birthYear = 1926,
                birthPlace = "Santo Domingo, República Dominicana",
                deathDateDisplay = "04 Dic 2004",
                deathYear = 2004,
                deathPlace = "Santo Domingo, República Dominicana",
                nationality = "Dominicana",
                residenceLocation = "Santo Domingo, RD",
                biography = "Madre de familia; su archivo fotográfico dio origen a este linaje digital.",
                treeOrigin = "Linaje Baldera Santos"
            ),
            PersonEntity(
                id = "p_7",
                gedcomXref = "@I7@",
                givenNames = "Lucía Beatriz",
                surnames = "Valdera",
                sex = SexType.FEMALE.name,
                isLiving = false,
                privacyLevel = PrivacyLevel.PUBLIC.name,
                birthDateDisplay = "1924",
                birthYear = 1924,
                isBirthApprox = true,
                birthPlace = "Santiago de los Caballeros, República Dominicana",
                deathDateDisplay = "2001",
                deathYear = 2001,
                deathPlace = "San Juan, Puerto Rico",
                nationality = "Dominicana / Estadounidense",
                residenceLocation = "San Juan, Puerto Rico",
                biography = "Registrada en censo con grafía 'Valdera' (variante fonética de Baldera). Dos matrimonios registrados.",
                treeOrigin = "Linaje Baldera Santos"
            ),
            PersonEntity(
                id = "p_8",
                gedcomXref = "@I8@",
                givenNames = "Carlos Eduardo",
                surnames = "Baldera Santos",
                sex = SexType.MALE.name,
                isLiving = true,
                privacyLevel = PrivacyLevel.PRIVATE_LIVING.name,
                birthDateDisplay = "19 May 1956",
                birthYear = 1956,
                birthPlace = "Santo Domingo, República Dominicana",
                nationality = "Dominicana",
                currentAddress = "Ensanche Piantini, C/ Gustavo Mejía Ricart #72",
                residenceLocation = "Santo Domingo, República Dominicana",
                socialLinks = "https://www.instagram.com/familia.balderasantos",
                biography = "Gestor del archivo familiar y coordinador de la migración GEDCOM desde MyHeritage.",
                treeOrigin = "Linaje Baldera Santos"
            ),
            PersonEntity(
                id = "p_9",
                gedcomXref = "@I9@",
                givenNames = "Elena Sofía",
                surnames = "Rojas",
                sex = SexType.FEMALE.name,
                isLiving = true,
                privacyLevel = PrivacyLevel.PRIVATE_LIVING.name,
                birthDateDisplay = "02 Oct 1960",
                birthYear = 1960,
                birthPlace = "Madrid, España",
                nationality = "Española / Dominicana",
                currentAddress = "Ensanche Piantini, Santo Domingo",
                residenceLocation = "Santo Domingo, República Dominicana",
                biography = "Investigadora de registros parroquiales iberoamericanos.",
                treeOrigin = "Linaje Baldera Santos"
            ),
            PersonEntity(
                id = "p_10",
                gedcomXref = "@I10@",
                givenNames = "Andrés Felipe",
                surnames = "Baldera Santos",
                sex = SexType.MALE.name,
                isLiving = true,
                privacyLevel = PrivacyLevel.PRIVATE_LIVING.name,
                birthDateDisplay = "11 Jul 1962",
                birthYear = 1962,
                birthPlace = "Santo Domingo, República Dominicana",
                nationality = "Dominicana",
                currentAddress = "Av. 27 de Febrero #310",
                residenceLocation = "Santo Domingo, República Dominicana",
                biography = "Hermano adoptado plenamente en la familia Baldera Santos en 1964.",
                treeOrigin = "Linaje Baldera Santos"
            ),
            PersonEntity(
                id = "p_11",
                gedcomXref = "@I11@",
                givenNames = "Valentina",
                surnames = "Baldera Rojas",
                sex = SexType.FEMALE.name,
                isLiving = true,
                privacyLevel = PrivacyLevel.PRIVATE_LIVING.name,
                birthDateDisplay = "28 Feb 1991",
                birthYear = 1991,
                birthPlace = "Nueva York, Estados Unidos",
                nationality = "Estadounidense / Dominicana",
                currentAddress = "Washington Heights, Broadway #4120",
                residenceLocation = "Nueva York, Estados Unidos",
                socialLinks = "https://www.youtube.com/@linajebaldera",
                biography = "Cuarta generación; lidera el cruce de segmentos de ADN y preservación documental.",
                treeOrigin = "Linaje Baldera Santos"
            ),
            PersonEntity(
                id = "p_12",
                gedcomXref = "@I12@",
                givenNames = "Mercedes Altagracia",
                surnames = "Peña",
                sex = SexType.FEMALE.name,
                isLiving = false,
                privacyLevel = PrivacyLevel.PUBLIC.name,
                birthDateDisplay = "1934",
                birthYear = 1934,
                birthPlace = "Moca, República Dominicana",
                deathDateDisplay = "2012",
                deathYear = 2012,
                deathPlace = "Santiago de los Caballeros, República Dominicana",
                nationality = "Dominicana",
                residenceLocation = "Santiago de los Caballeros, RD",
                biography = "Segunda esposa de José Alejandro Baldera Mendoza (unión registrada en 1966).",
                treeOrigin = "Rama Peña Cibao"
            ),
            PersonEntity(
                id = "p_13",
                gedcomXref = "@I13@",
                givenNames = "Miguel Ángel",
                surnames = "Baldera Peña",
                sex = SexType.MALE.name,
                isLiving = true,
                privacyLevel = PrivacyLevel.PRIVATE_LIVING.name,
                birthDateDisplay = "07 Ago 1968",
                birthYear = 1968,
                birthPlace = "Santiago de los Caballeros, República Dominicana",
                nationality = "Dominicana",
                currentAddress = "Los Jardines Metropolitanos, Calle 4 #18",
                residenceLocation = "Santiago de los Caballeros, República Dominicana",
                biography = "Medio hermano por parte de padre; arquitecto e historiador del Cibao.",
                treeOrigin = "Rama Peña Cibao"
            ),
            PersonEntity(
                id = "p_14",
                gedcomXref = "@I14@",
                givenNames = "Héctor Luis",
                surnames = "Colón",
                sex = SexType.MALE.name,
                isLiving = false,
                privacyLevel = PrivacyLevel.PUBLIC.name,
                birthDateDisplay = "1920",
                birthYear = 1920,
                birthPlace = "Ponce, Puerto Rico",
                deathDateDisplay = "1994",
                deathYear = 1994,
                deathPlace = "San Juan, Puerto Rico",
                nationality = "Puertorriqueña / Estadounidense",
                residenceLocation = "San Juan, Puerto Rico",
                biography = "Primer esposo de Lucía Beatriz Valdera (unión 1945–1952).",
                treeOrigin = "Rama Caribe San Juan"
            ),
            PersonEntity(
                id = "p_15",
                gedcomXref = "@I15@",
                givenNames = "Arturo Ramón",
                surnames = "Vargas",
                sex = SexType.MALE.name,
                isLiving = false,
                privacyLevel = PrivacyLevel.PUBLIC.name,
                birthDateDisplay = "1922",
                birthYear = 1922,
                birthPlace = "San Juan, Puerto Rico",
                deathDateDisplay = "2008",
                deathYear = 2008,
                deathPlace = "San Juan, Puerto Rico",
                nationality = "Puertorriqueña / Estadounidense",
                residenceLocation = "San Juan, Puerto Rico",
                biography = "Segundo esposo de Lucía Beatriz Valdera en Puerto Rico (1955).",
                treeOrigin = "Rama Caribe San Juan"
            )
        )

        val families = listOf(
            FamilyEntity(
                id = "f_1",
                gedcomXref = "@F1@",
                partner1Id = "p_1",
                partner2Id = "p_2",
                unionType = UnionType.MARRIAGE.name,
                marriageDate = "1919",
                marriagePlace = "La Vega, República Dominicana"
            ),
            FamilyEntity(
                id = "f_2",
                gedcomXref = "@F2@",
                partner1Id = "p_3",
                partner2Id = "p_4",
                unionType = UnionType.MARRIAGE.name,
                marriageDate = "1924",
                marriagePlace = "Santo Domingo, República Dominicana"
            ),
            FamilyEntity(
                id = "f_3",
                gedcomXref = "@F3@",
                partner1Id = "p_5",
                partner2Id = "p_6",
                unionType = UnionType.MARRIAGE.name,
                marriageDate = "10 Ago 1953",
                marriagePlace = "Catedral Primada, Santo Domingo"
            ),
            FamilyEntity(
                id = "f_4",
                gedcomXref = "@F4@",
                partner1Id = "p_8",
                partner2Id = "p_9",
                unionType = UnionType.MARRIAGE.name,
                marriageDate = "20 Jun 1987",
                marriagePlace = "Santo Domingo, República Dominicana"
            ),
            FamilyEntity(
                id = "f_5",
                gedcomXref = "@F5@",
                partner1Id = "p_5",
                partner2Id = "p_12",
                unionType = UnionType.MARRIAGE.name,
                marriageDate = "14 Feb 1966",
                marriagePlace = "Santiago de los Caballeros, República Dominicana"
            ),
            FamilyEntity(
                id = "f_6",
                gedcomXref = "@F6@",
                partner1Id = "p_14",
                partner2Id = "p_7",
                unionType = UnionType.DIVORCED.name,
                marriageDate = "1945",
                marriagePlace = "Santiago de los Caballeros, RD"
            ),
            FamilyEntity(
                id = "f_7",
                gedcomXref = "@F7@",
                partner1Id = "p_15",
                partner2Id = "p_7",
                unionType = UnionType.MARRIAGE.name,
                marriageDate = "1955",
                marriagePlace = "San Juan, Puerto Rico"
            )
        )

        val children = listOf(
            FamilyChildEntity("f_1", "p_5", ChildRelationType.BIOLOGICAL.name, 1),
            FamilyChildEntity("f_1", "p_7", ChildRelationType.BIOLOGICAL.name, 2),
            FamilyChildEntity("f_2", "p_6", ChildRelationType.BIOLOGICAL.name, 1),
            FamilyChildEntity("f_3", "p_8", ChildRelationType.BIOLOGICAL.name, 1),
            FamilyChildEntity("f_3", "p_10", ChildRelationType.ADOPTED.name, 2),
            FamilyChildEntity("f_4", "p_11", ChildRelationType.BIOLOGICAL.name, 1),
            FamilyChildEntity("f_5", "p_13", ChildRelationType.BIOLOGICAL.name, 1)
        )

        val events = listOf(
            EventEntity("e_1", "p_1", EventType.BIRTH.name, "abt. 1888", 1888, true, "Sevilla, España", 37.3891, -5.9845, "Nacimiento estimado en registro parroquial"),
            EventEntity("e_2", "p_1", EventType.MIGRATION.name, "1914", 1914, false, "Santiago, República Dominicana", 19.4517, -70.6970, "Llegada en vapor atlántico al Cibao"),
            EventEntity("e_3", "p_3", EventType.BIRTH.name, "abt. 1892", 1892, true, "Tenerife, Canarias, España", 28.4636, -16.2518, "Origen insular"),
            EventEntity("e_4", "p_3", EventType.MIGRATION.name, "1918", 1918, false, "Santo Domingo, República Dominicana", 18.4861, -69.9312, "Establecimiento comercial en Ciudad Colonial"),
            EventEntity("e_5", "p_5", EventType.BAPTISM.name, "1921", 1921, false, "Santiago, República Dominicana", 19.4517, -70.6970, "Bautismo registrado en parroquia mayor"),
            EventEntity("e_6", "p_7", EventType.MIGRATION.name, "1952", 1952, false, "San Juan, Puerto Rico", 18.4655, -66.1057, "Traslado familiar"),
            EventEntity("e_7", "p_8", EventType.CENSUS.name, "1970", 1970, false, "Santo Domingo, República Dominicana", 18.4861, -69.9312, "Empadronamiento estudiantil"),
            EventEntity("e_8", "p_11", EventType.MIGRATION.name, "1991", 1991, false, "Nueva York, Estados Unidos", 40.7128, -74.0060, "Nacimiento y residencia en Nueva York")
        )

        val sources = listOf(
            SourceEntity(
                id = "s_1",
                personId = "p_1",
                title = "Manifiesto de Pasajeros Puerto Plata 1914",
                repositoryName = "Archivo General de la Nación (RD)",
                citationText = "Folio 42, Lista de embarque Sevilla - Puerto Plata, Mateo Baldera (26 años).",
                documentType = "REGISTRO_MIGRATORIO",
                mediaKind = MediaKind.DOCUMENT.name,
                storyText = "Crónica de llegada en el vapor de 1914 rumbo al valle del Cibao.",
                ocrExtractedText = "Pasajero: Mateo Antonio Baldera · Edad aprox.: 26 · Procedencia: Sevilla",
                taggedFacesSummary = "Mateo A. Baldera"
            ),
            SourceEntity(
                id = "s_2",
                personId = "p_5",
                title = "Acta de Matrimonio Baldera - Santos (1953)",
                repositoryName = "Oficialía Civil 1ra Circunscripción",
                citationText = "Libro 18, Acta 304, 10 de agosto de 1953, Santo Domingo.",
                documentType = "ACTA_MATRIMONIO",
                mediaKind = MediaKind.DOCUMENT.name,
                ocrExtractedText = "Contrayentes: José Alejandro Baldera Mendoza y Carmen Rosa Santos De León.",
                taggedFacesSummary = "José A. Baldera, Carmen R. Santos"
            ),
            SourceEntity(
                id = "s_3",
                personId = "p_11",
                title = "Video Reunión Familiar Baldera Rojas (Archivo Social)",
                repositoryName = "Redes Familiares · YouTube",
                citationText = "Grabación familiar en Santo Domingo y Nueva York (1998–2024).",
                documentType = "VIDEO_REDES",
                mediaKind = MediaKind.VIDEO.name,
                externalUrl = "https://www.youtube.com/@linajebaldera",
                storyText = "Testimonios grabados sobre la travesía desde Sevilla y Canarias hacia el Caribe.",
                taggedFacesSummary = "Carlos E. Baldera, Valentina Baldera, Miguel Á. Baldera"
            )
        )

        val logs = listOf(
            AuditLogEntity(
                id = "a_1",
                entityType = "GEDCOM_IMPORT",
                entityId = "tree_starter",
                action = "IMPORT",
                summary = "Árbol inicial cargado (15 individuos, 7 uniones incluyendo múltiples esposas/esposos y medio hermanos).",
                actorName = "Sistema Linaje"
            )
        )

        return StarterBundle(persons, families, children, events, sources, logs)
    }
}

data class StarterBundle(
    val persons: List<PersonEntity>,
    val families: List<FamilyEntity>,
    val children: List<FamilyChildEntity>,
    val events: List<EventEntity>,
    val sources: List<SourceEntity>,
    val logs: List<AuditLogEntity>
)
