package org.jellyfin.androidtv.data.saga

/** Where a title sits when a saga's story splits in two (X-Men: Days of Future Past rewrites the past). */
enum class SagaBranch { MAIN, ORIGINAL, REWRITTEN }

/**
 * One film or series of a saga. It is found in the library by its original or French title
 * (punctuation and accents ignored) and its year (± 1).
 */
data class SagaTitle(
	val key: String,
	val titles: List<String>,
	val year: Int,
	/** When the story takes place, shown in the "story" order */
	val era: String? = null,
	val branch: SagaBranch = SagaBranch.MAIN,
)

data class SagaOrder(
	val id: String,
	val name: String,
	val description: String,
	val keys: List<String>,
	/** Group the titles by branch (two timelines) instead of one row */
	val branched: Boolean = false,
	val showEras: Boolean = false,
)

data class Saga(
	val id: String,
	val name: String,
	/** Title whose background and logo represent the saga */
	val heroKey: String,
	val titles: List<SagaTitle>,
	val orders: List<SagaOrder>,
) {
	fun title(key: String) = titles.firstOrNull { it.key == key }
}

/**
 * The sagas known by the app, with their viewing orders.
 * To add a new release: add a SagaTitle, then its key in each order.
 */
object SagaCatalog {
	private val xMen = Saga(
		id = "xmen",
		name = "X-Men",
		heroKey = "xmen",
		titles = listOf(
			SagaTitle("xmen", listOf("X-Men"), 2000, "Années 2000", SagaBranch.ORIGINAL),
			SagaTitle("x2", listOf("X2", "X2: X-Men United", "X-Men 2"), 2003, "Années 2000", SagaBranch.ORIGINAL),
			SagaTitle("last", listOf("X-Men: The Last Stand", "X-Men : L'Affrontement final"), 2006, "Années 2000", SagaBranch.ORIGINAL),
			SagaTitle("origins", listOf("X-Men Origins: Wolverine", "X-Men Origins : Wolverine"), 2009, "1845 – 1979"),
			SagaTitle("first", listOf("X-Men: First Class", "X-Men : Le Commencement"), 2011, "1962"),
			SagaTitle("wolverine", listOf("The Wolverine", "Wolverine : Le Combat de l'immortel"), 2013, "Années 2000", SagaBranch.ORIGINAL),
			SagaTitle("dofp", listOf("X-Men: Days of Future Past", "X-Men : Days of Future Past"), 2014, "1973 ↔ 2023"),
			SagaTitle("deadpool", listOf("Deadpool"), 2016, "Années 2010", SagaBranch.REWRITTEN),
			SagaTitle("apocalypse", listOf("X-Men: Apocalypse", "X-Men : Apocalypse"), 2016, "1983", SagaBranch.REWRITTEN),
			SagaTitle("logan", listOf("Logan"), 2017, "2029", SagaBranch.REWRITTEN),
			SagaTitle("deadpool2", listOf("Deadpool 2"), 2018, "Années 2010", SagaBranch.REWRITTEN),
			SagaTitle("phoenix", listOf("Dark Phoenix", "X-Men: Dark Phoenix", "X-Men : Dark Phoenix"), 2019, "1992", SagaBranch.REWRITTEN),
			SagaTitle("newmutants", listOf("The New Mutants", "Les Nouveaux Mutants"), 2020, "Années 2010", SagaBranch.REWRITTEN),
			SagaTitle("deadpoolwolverine", listOf("Deadpool & Wolverine", "Deadpool and Wolverine"), 2024, "Multivers", SagaBranch.REWRITTEN),
		),
		orders = listOf(
			SagaOrder(
				id = "release",
				name = "Sortie",
				description = "L'ordre de sortie au cinéma. Le plus simple pour une première fois.",
				keys = listOf("xmen", "x2", "last", "origins", "first", "wolverine", "dofp", "deadpool", "apocalypse", "logan", "deadpool2", "phoenix", "newmutants", "deadpoolwolverine"),
			),
			SagaOrder(
				id = "story",
				name = "Histoire",
				description = "L'ordre des événements. Days of Future Past change le passé : la saga se sépare en deux lignes temporelles.",
				keys = listOf("origins", "first", "dofp", "apocalypse", "phoenix", "xmen", "x2", "last", "wolverine", "deadpool", "deadpool2", "logan", "deadpoolwolverine"),
				branched = true,
				showEras = true,
			),
			SagaOrder(
				id = "recommended",
				name = "Recommandé",
				description = "L'ordre conseillé par les fans, sans Origins ni Dark Phoenix. Les Deadpool se regardent en bonus.",
				keys = listOf("xmen", "x2", "last", "first", "wolverine", "dofp", "apocalypse", "logan"),
			),
			SagaOrder(
				id = "wolverine",
				name = "Parcours Wolverine",
				description = "Uniquement l'histoire de Logan, de bout en bout.",
				keys = listOf("origins", "xmen", "x2", "last", "wolverine", "dofp", "logan", "deadpoolwolverine"),
			),
		),
	)

	val all = listOf(xMen)

	/** A saga shows only when the library has at least this many of its titles */
	const val MIN_OWNED = 3
}
