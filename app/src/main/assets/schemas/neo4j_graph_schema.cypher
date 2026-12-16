// ============================================================================
// LINAJE GENEALOGY PLATFORM - NEO4J 5.x GRAPH MODEL & CONSTRAINTS
// Modelo de Grafos para parentesco rápido, matrimonios, adopciones y descenso
// ============================================================================

// 1. CONSTRAINTS DE UNICIDAD E ÍNDICES DE BÚSQUEDA
CREATE CONSTRAINT person_id_unique IF NOT EXISTS
FOR (p:Person) REQUIRE p.id IS UNIQUE;

CREATE CONSTRAINT family_id_unique IF NOT EXISTS
FOR (f:Family) REQUIRE f.id IS UNIQUE;

CREATE CONSTRAINT place_key_unique IF NOT EXISTS
FOR (pl:Place) REQUIRE pl.normalizedName IS UNIQUE;

CREATE INDEX person_surname_idx IF NOT EXISTS
FOR (p:Person) ON (p.surnames, p.soundexSurname);

CREATE FULLTEXT INDEX person_fuzzy_idx IF NOT EXISTS
FOR (p:Person) ON EACH [p.givenNames, p.surnames, p.metaphoneKey];

// 2. MODELO DE NODOS Y RELACIONES
// (:Person {
//   id: String,
//   gedcomXref: String,
//   givenNames: String,
//   surnames: String,
//   sex: 'M'|'F'|'X'|'U',
//   isLiving: Boolean,
//   birthYear: Integer,
//   deathYear: Integer,
//   soundexSurname: String
// })
//
// (:Family {
//   id: String,
//   gedcomXref: String,
//   unionType: 'MARRIAGE'|'CIVIL_UNION'|'COMMON_LAW'|'DIVORCED',
//   marriageYear: Integer
// })
//
// Relaciones directas de grafo (optimizan traversal O(log N) sin JOINs):
//   (:Person)-[:PARENT_OF {type: 'BIOLOGICAL'|'ADOPTED'|'FOSTER'}]->(:Person)
//   (:Person)-[:SPOUSE_OF {unionType: 'MARRIAGE'|'DIVORCED', year: Integer}]-(:Person)
//   (:Person)-[:PARTNER_IN]->(:Family)<-[:CHILD_IN {type: 'BIOLOGICAL'|'ADOPTED'}]-(:Person)
//   (:Person)-[:BORN_IN {year: Integer, approx: Boolean}]->(:Place)
//   (:Person)-[:MIGRATED_TO {year: Integer, order: Integer}]->(:Place)

// 3. CONSULTA DE PARENTESCO MÁS CERCANO ("¿Cómo se relaciona A con B?")
// MATCH path = shortestPath(
//   (a:Person {id: $personAId})-[:PARENT_OF|SPOUSE_OF*..12]-(b:Person {id: $personBId})
// )
// RETURN [n IN nodes(path) | n.givenNames + ' ' + n.surnames] AS cadena,
//        [r IN relationships(path) | type(r)] AS vinculos,
//        length(path) AS distancia;

// 4. ÁRBOL DE ANCESTROS (PEDIGRÍ HASTA 6 GENERACIONES)
// MATCH path = (root:Person {id: $rootId})<-[:PARENT_OF*1..6]-(ancestor:Person)
// WHERE ancestor.isLiving = false OR $includeLiving = true
// RETURN path;

// 5. ÁRBOL DE DESCENDENCIA COMPLETA (INCLUYENDO ADOPCIONES Y MÚLTIPLES UNIONES)
// MATCH path = (ancestor:Person {id: $ancestorId})-[:PARENT_OF*1..8]->(descendant:Person)
// OPTIONAL MATCH (descendant)-[s:SPOUSE_OF]-(partner:Person)
// RETURN path, collect({partner: partner, unionType: s.unionType}) AS uniones;

// 6. DETECCIÓN DE POSIBLES DUPLICADOS ENTRE ÁRBOLES MIGRADOS (SMART MATCHES)
// MATCH (a:Person), (b:Person)
// WHERE a.treeId <> b.treeId
//   AND a.soundexSurname = b.soundexSurname
//   AND abs(coalesce(a.birthYear, 0) - coalesce(b.birthYear, 0)) <= 3
// RETURN a, b, apoc.text.levenshteinSimilarity(a.givenNames, b.givenNames) AS score
// ORDER BY score DESC LIMIT 25;
