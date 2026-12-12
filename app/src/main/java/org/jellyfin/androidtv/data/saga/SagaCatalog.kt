package org.jellyfin.androidtv.data.saga

import kotlin.math.abs

/**
 * One film or series of a saga. It is found in the library by one of its [titles]
 * (original or French; punctuation and accents ignored) and its [year] (± 1).
 */
data class SagaTitle(
	val key: String,
	val titles: List<String>,
	val year: Int,
	/** When the story takes place, shown in story orders */
	val era: String? = null,
	/** Row of the title in grouped orders (era, timeline…) */
	val group: String? = null,
	/** Shown faded in grouped orders (erased timeline) */
	val faded: Boolean = false,
	/** Announced but not released yet: its expected release, e.g. "Mai 2027" */
	val upcoming: String? = null,
	/** The timeline splits in two after this title (drawn as a fork) */
	val splits: Boolean = false,
)

data class SagaOrder(
	val id: String,
	val name: String,
	val description: String,
	val keys: List<String>,
	/** One row per [SagaTitle.group] instead of a single row */
	val grouped: Boolean = false,
	val showEras: Boolean = false,
	/** Chapters of ungrouped orders: title key → name of the chapter it starts */
	val chapters: Map<String, String> = emptyMap(),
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

private fun t(
	key: String,
	year: Int,
	vararg titles: String,
	era: String? = null,
	group: String? = null,
	faded: Boolean = false,
	upcoming: String? = null,
	splits: Boolean = false,
) = SagaTitle(key, titles.toList(), year, era, group, faded, upcoming, splits)

private fun release(keys: String, chapters: Map<String, String> = emptyMap()) =
	SagaOrder("release", "Sortie", "L'ordre de sortie. Le plus simple pour une première fois.", keys.split(" "), chapters = chapters)

private fun story(keys: String, description: String = "L'ordre des événements de l'histoire.") =
	SagaOrder("story", "Histoire", description, keys.split(" "), grouped = true, showEras = true)

/**
 * The sagas known by the app, with their viewing orders.
 * To add a new release: add a title with t(…), then its key in each order.
 */
object SagaCatalog {
	/** A saga shows only when the library has at least this many of its titles */
	const val MIN_OWNED = 3

	private const val BEFORE_SPLIT = "Avant la bifurcation"
	private const val ORIGINAL_LINE = "Ligne effacée"
	private const val NEW_LINE = "Ligne réécrite"

	private val xMen = Saga(
		id = "xmen", name = "X-Men", heroKey = "xmen",
		titles = listOf(
			t("xmen", 2000, "X-Men", era = "Années 2000", group = ORIGINAL_LINE, faded = true),
			t("x2", 2003, "X2", "X2: X-Men United", "X-Men 2", era = "Années 2000", group = ORIGINAL_LINE, faded = true),
			t("last", 2006, "X-Men: The Last Stand", "X-Men : L'Affrontement final", era = "Années 2000", group = ORIGINAL_LINE, faded = true),
			t("origins", 2009, "X-Men Origins: Wolverine", era = "1845 – 1979", group = BEFORE_SPLIT),
			t("first", 2011, "X-Men: First Class", "X-Men : Le Commencement", era = "1962", group = BEFORE_SPLIT),
			t("wolverine", 2013, "The Wolverine", "Wolverine : Le Combat de l'immortel", era = "Années 2000", group = ORIGINAL_LINE, faded = true),
			t("dofp", 2014, "X-Men: Days of Future Past", era = "1973 ↔ 2023", group = BEFORE_SPLIT, splits = true),
			t("deadpool", 2016, "Deadpool", era = "Années 2010", group = NEW_LINE),
			t("apocalypse", 2016, "X-Men: Apocalypse", era = "1983", group = NEW_LINE),
			t("logan", 2017, "Logan", era = "2029", group = NEW_LINE),
			t("deadpool2", 2018, "Deadpool 2", era = "Années 2010", group = NEW_LINE),
			t("phoenix", 2019, "Dark Phoenix", "X-Men: Dark Phoenix", era = "1992", group = NEW_LINE),
			t("newmutants", 2020, "The New Mutants", "Les Nouveaux Mutants", group = NEW_LINE),
			t("deadpoolwolverine", 2024, "Deadpool & Wolverine", "Deadpool and Wolverine", era = "Multivers", group = NEW_LINE),
		),
		orders = listOf(
			release("xmen x2 last origins first wolverine dofp deadpool apocalypse logan deadpool2 phoenix newmutants deadpoolwolverine"),
			story(
				"origins first dofp apocalypse phoenix xmen x2 last wolverine deadpool deadpool2 logan deadpoolwolverine",
				"L'ordre des événements. Days of Future Past change le passé : la saga se sépare en deux lignes temporelles.",
			),
			SagaOrder("recommended", "Recommandé", "L'ordre conseillé par les fans, sans Origins ni Dark Phoenix. Les Deadpool se regardent en bonus.",
				"xmen x2 last first wolverine dofp apocalypse logan".split(" ")),
			SagaOrder("wolverine", "Parcours Wolverine", "Uniquement l'histoire de Logan, de bout en bout.",
				"origins xmen x2 last wolverine dofp logan deadpoolwolverine".split(" ")),
		),
	)

	private val starWars = Saga(
		id = "starwars", name = "Star Wars", heroKey = "ep4",
		titles = listOf(
			t("acolyte", 2024, "The Acolyte", era = "132 av. BY", group = "Haute République"),
			t("ep1", 1999, "Star Wars: Episode I - The Phantom Menace", "Star Wars, épisode I : La Menace fantôme", era = "32 av. BY", group = "Chute de la République"),
			t("ep2", 2002, "Star Wars: Episode II - Attack of the Clones", "Star Wars, épisode II : L'Attaque des clones", era = "22 av. BY", group = "Chute de la République"),
			t("clonewars", 2008, "Star Wars: The Clone Wars", era = "22 – 19 av. BY", group = "Chute de la République"),
			t("ep3", 2005, "Star Wars: Episode III - Revenge of the Sith", "Star Wars, épisode III : La Revanche des Sith", era = "19 av. BY", group = "Chute de la République"),
			t("badbatch", 2021, "Star Wars: The Bad Batch", era = "19 – 18 av. BY", group = "Règne de l'Empire"),
			t("maul", 2026, "Maul: Shadow Lord", "Star Wars: Maul - Shadow Lord", group = "Règne de l'Empire"),
			t("solo", 2018, "Solo: A Star Wars Story", era = "13 – 10 av. BY", group = "Règne de l'Empire"),
			t("obiwan", 2022, "Obi-Wan Kenobi", era = "9 av. BY", group = "Règne de l'Empire"),
			t("andor", 2022, "Andor", "Star Wars: Andor", era = "5 – 1 av. BY", group = "Règne de l'Empire"),
			t("rebels", 2014, "Star Wars Rebels", era = "5 – 1 av. BY", group = "Règne de l'Empire"),
			t("rogueone", 2016, "Rogue One: A Star Wars Story", era = "0 BY", group = "Rébellion"),
			t("ep4", 1977, "Star Wars", "Star Wars: Episode IV - A New Hope", "Star Wars, épisode IV : Un nouvel espoir", "La Guerre des étoiles", era = "0 BY", group = "Rébellion"),
			t("ep5", 1980, "The Empire Strikes Back", "Star Wars: Episode V - The Empire Strikes Back", "Star Wars, épisode V : L'Empire contre-attaque", era = "3 ap. BY", group = "Rébellion"),
			t("ep6", 1983, "Return of the Jedi", "Star Wars: Episode VI - Return of the Jedi", "Star Wars, épisode VI : Le Retour du Jedi", era = "4 ap. BY", group = "Rébellion"),
			t("mando", 2019, "The Mandalorian", era = "9 ap. BY", group = "Nouvelle République"),
			t("bobafett", 2021, "The Book of Boba Fett", "Le Livre de Boba Fett", era = "9 ap. BY", group = "Nouvelle République"),
			t("skeleton", 2024, "Star Wars: Skeleton Crew", era = "9 ap. BY", group = "Nouvelle République"),
			t("mandogrogu", 2026, "The Mandalorian and Grogu", "The Mandalorian & Grogu", group = "Nouvelle République"),
			t("ahsoka", 2023, "Ahsoka", era = "11 ap. BY", group = "Nouvelle République"),
			t("ep7", 2015, "Star Wars: The Force Awakens", "Star Wars: Episode VII - The Force Awakens", "Star Wars : Le Réveil de la Force", era = "34 ap. BY", group = "Premier Ordre"),
			t("ep8", 2017, "Star Wars: The Last Jedi", "Star Wars : Les Derniers Jedi", era = "34 ap. BY", group = "Premier Ordre"),
			t("ep9", 2019, "Star Wars: The Rise of Skywalker", "Star Wars : L'Ascension de Skywalker", era = "35 ap. BY", group = "Premier Ordre"),
			t("starfighter", 2027, "Star Wars: Starfighter", group = "Après la saga Skywalker", upcoming = "Mai 2027"),
		),
		orders = listOf(
			release(
				"ep4 ep5 ep6 ep1 ep2 clonewars ep3 rebels ep7 rogueone ep8 solo mando ep9 badbatch bobafett obiwan andor ahsoka acolyte skeleton maul mandogrogu starfighter",
				mapOf("ep4" to "Trilogie originale", "ep1" to "Prélogie", "ep7" to "Ère Disney"),
			),
			story("acolyte ep1 ep2 clonewars ep3 badbatch maul solo obiwan andor rebels rogueone ep4 ep5 ep6 mando bobafett skeleton mandogrogu ahsoka ep7 ep8 ep9 starfighter"),
			SagaOrder("machete", "Machete", "L'ordre fan le plus connu : la prélogie devient un grand flashback avant le dénouement, sans l'épisode I.",
				"ep4 ep5 ep2 ep3 ep6 ep7 ep8 ep9".split(" ")),
			SagaOrder("skywalker", "Saga Skywalker", "Uniquement les neuf épisodes, dans l'ordre des numéros.",
				"ep1 ep2 ep3 ep4 ep5 ep6 ep7 ep8 ep9".split(" ")),
		),
	)

	private val marvel = Saga(
		id = "marvel", name = "Marvel", heroKey = "avengers",
		titles = listOf(
			t("ironman", 2008, "Iron Man", era = "2010", group = "2010 – 2012"),
			t("hulk", 2008, "The Incredible Hulk", "L'Incroyable Hulk", era = "2011", group = "2010 – 2012"),
			t("ironman2", 2010, "Iron Man 2", era = "2011", group = "2010 – 2012"),
			t("thor", 2011, "Thor", era = "2011", group = "2010 – 2012"),
			t("firstavenger", 2011, "Captain America: The First Avenger", "Captain America : First Avenger", era = "1943 – 1945", group = "Les origines"),
			t("avengers", 2012, "The Avengers", "Avengers", "Marvel's The Avengers", era = "2012", group = "2010 – 2012"),
			t("ironman3", 2013, "Iron Man 3", era = "2012", group = "Après New York"),
			t("darkworld", 2013, "Thor: The Dark World", "Thor : Le Monde des ténèbres", era = "2013", group = "Après New York"),
			t("wintersoldier", 2014, "Captain America: The Winter Soldier", "Captain America : Le Soldat de l'hiver", era = "2014", group = "Après New York"),
			t("guardians", 2014, "Guardians of the Galaxy", "Les Gardiens de la Galaxie", era = "2014", group = "Après New York"),
			t("guardians2", 2017, "Guardians of the Galaxy Vol. 2", "Les Gardiens de la Galaxie Vol. 2", era = "2014", group = "Après New York"),
			t("ultron", 2015, "Avengers: Age of Ultron", "Avengers : L'Ère d'Ultron", era = "2015", group = "Après New York"),
			t("antman", 2015, "Ant-Man", era = "2015", group = "Après New York"),
			t("civilwar", 2016, "Captain America: Civil War", era = "2016", group = "Après New York"),
			t("blackwidow", 2021, "Black Widow", era = "2016", group = "Après New York"),
			t("blackpanther", 2018, "Black Panther", era = "2016", group = "Après New York"),
			t("homecoming", 2017, "Spider-Man: Homecoming", era = "2016", group = "Après New York"),
			t("strange", 2016, "Doctor Strange", era = "2016 – 2017", group = "Après New York"),
			t("captainmarvel", 2019, "Captain Marvel", era = "1995", group = "Les origines"),
			t("ragnarok", 2017, "Thor: Ragnarok", era = "2017", group = "La guerre de l'Infini"),
			t("antwasp", 2018, "Ant-Man and the Wasp", "Ant-Man et la Guêpe", era = "2018", group = "La guerre de l'Infini"),
			t("infinitywar", 2018, "Avengers: Infinity War", era = "2018", group = "La guerre de l'Infini"),
			t("endgame", 2019, "Avengers: Endgame", era = "2018 – 2023", group = "La guerre de l'Infini"),
			t("farfromhome", 2019, "Spider-Man: Far From Home", era = "2024", group = "Après le Blip"),
			t("shangchi", 2021, "Shang-Chi and the Legend of the Ten Rings", "Shang-Chi et la Légende des Dix Anneaux", era = "2024", group = "Après le Blip"),
			t("eternals", 2021, "Eternals", "Les Éternels", era = "2024", group = "Après le Blip"),
			t("nowayhome", 2021, "Spider-Man: No Way Home", era = "2024", group = "Après le Blip"),
			t("multiverse", 2022, "Doctor Strange in the Multiverse of Madness", era = "2024", group = "Après le Blip"),
			t("loveandthunder", 2022, "Thor: Love and Thunder", "Thor : Love and Thunder", era = "2025", group = "Après le Blip"),
			t("wakandaforever", 2022, "Black Panther: Wakanda Forever", era = "2025", group = "Après le Blip"),
			t("quantumania", 2023, "Ant-Man and the Wasp: Quantumania", "Ant-Man et la Guêpe : Quantumania", group = "Après le Blip"),
			t("guardians3", 2023, "Guardians of the Galaxy Vol. 3", "Les Gardiens de la Galaxie : Volume 3", group = "Après le Blip"),
			t("marvels", 2023, "The Marvels", group = "Après le Blip"),
			t("bravenewworld", 2025, "Captain America: Brave New World", group = "Après le Blip"),
			t("thunderbolts", 2025, "Thunderbolts*", "Thunderbolts", group = "Après le Blip"),
			t("brandnewday", 2026, "Spider-Man: Brand New Day", group = "Après le Blip"),
			t("deadpoolwolverine", 2024, "Deadpool & Wolverine", "Deadpool and Wolverine", group = "Multivers"),
			t("fantasticfour", 2025, "The Fantastic Four: First Steps", "Les 4 Fantastiques : Premiers pas", group = "Multivers"),
			t("doomsday", 2026, "Avengers: Doomsday", group = "Multivers", upcoming = "18 déc. 2026"),
			t("secretwars", 2027, "Avengers: Secret Wars", group = "Multivers", upcoming = "Déc. 2027"),
			t("xmen2028", 2028, "X-Men", group = "Multivers", upcoming = "Mai 2028"),
		),
		orders = listOf(
			release(
				"ironman hulk ironman2 thor firstavenger avengers ironman3 darkworld wintersoldier guardians ultron antman civilwar strange guardians2 homecoming ragnarok blackpanther infinitywar antwasp captainmarvel endgame farfromhome blackwidow shangchi eternals nowayhome multiverse loveandthunder wakandaforever quantumania guardians3 marvels deadpoolwolverine bravenewworld thunderbolts fantasticfour brandnewday doomsday secretwars xmen2028",
				mapOf(
					"ironman" to "Phase 1", "ironman3" to "Phase 2", "civilwar" to "Phase 3",
					"blackwidow" to "Phase 4", "quantumania" to "Phase 5", "fantasticfour" to "Phase 6",
				),
			),
			story(
				"firstavenger captainmarvel ironman ironman2 hulk thor avengers ironman3 darkworld wintersoldier guardians guardians2 ultron antman civilwar blackwidow blackpanther homecoming strange ragnarok antwasp infinitywar endgame farfromhome shangchi eternals nowayhome multiverse loveandthunder wakandaforever quantumania guardians3 marvels bravenewworld thunderbolts brandnewday deadpoolwolverine fantasticfour doomsday secretwars xmen2028",
				"L'ordre des événements, popularisé par Disney+. Après Endgame, il suit à peu près l'ordre de sortie.",
			),
			SagaOrder("essential", "Essentiel", "Uniquement les films qui font avancer l'histoire des Avengers, sans détours.",
				"ironman firstavenger avengers wintersoldier guardians ultron civilwar strange ragnarok blackpanther infinitywar captainmarvel endgame".split(" ")),
		),
	)

	private val alien = Saga(
		id = "alien", name = "Alien", heroKey = "alien",
		titles = listOf(
			t("alien", 1979, "Alien", "Alien, le huitième passager", era = "2122"),
			t("aliens", 1986, "Aliens", "Aliens, le retour", era = "2179"),
			t("alien3", 1992, "Alien³", "Alien 3", era = "2179"),
			t("resurrection", 1997, "Alien: Resurrection", "Alien, la résurrection", era = "2381"),
			t("prometheus", 2012, "Prometheus", era = "2093"),
			t("covenant", 2017, "Alien: Covenant", era = "2104"),
			t("earth", 2025, "Alien: Earth", era = "2120"),
			t("romulus", 2024, "Alien: Romulus", era = "2142"),
		),
		orders = listOf(
			release("alien aliens alien3 resurrection prometheus covenant romulus earth"),
			SagaOrder("story", "Histoire", "L'ordre des événements : les préquelles de Ridley Scott d'abord.",
				"prometheus covenant earth alien romulus aliens alien3 resurrection".split(" "), showEras = true),
		),
	)

	private val middleEarth = Saga(
		id = "middleearth", name = "La Terre du Milieu", heroKey = "fellowship",
		titles = listOf(
			t("fellowship", 2001, "The Lord of the Rings: The Fellowship of the Ring", "Le Seigneur des anneaux : La Communauté de l'anneau", era = "Troisième Âge"),
			t("towers", 2002, "The Lord of the Rings: The Two Towers", "Le Seigneur des anneaux : Les Deux Tours", era = "Troisième Âge"),
			t("king", 2003, "The Lord of the Rings: The Return of the King", "Le Seigneur des anneaux : Le Retour du roi", era = "Troisième Âge"),
			t("hobbit1", 2012, "The Hobbit: An Unexpected Journey", "Le Hobbit : Un voyage inattendu", era = "Troisième Âge"),
			t("hobbit2", 2013, "The Hobbit: The Desolation of Smaug", "Le Hobbit : La Désolation de Smaug", era = "Troisième Âge"),
			t("hobbit3", 2014, "The Hobbit: The Battle of the Five Armies", "Le Hobbit : La Bataille des cinq armées", era = "Troisième Âge"),
			t("ringsofpower", 2022, "The Lord of the Rings: The Rings of Power", "Le Seigneur des anneaux : Les Anneaux de pouvoir", era = "Deuxième Âge"),
			t("rohirrim", 2024, "The Lord of the Rings: The War of the Rohirrim", "Le Seigneur des anneaux : La Guerre des Rohirrim", era = "Troisième Âge"),
			t("gollum", 2027, "The Lord of the Rings: The Hunt for Gollum", era = "Troisième Âge", upcoming = "Déc. 2027"),
		),
		orders = listOf(
			release("fellowship towers king hobbit1 hobbit2 hobbit3 ringsofpower rohirrim gollum"),
			SagaOrder("story", "Histoire", "L'ordre des événements. La plupart des fans conseillent quand même la sortie pour une première fois.",
				"ringsofpower rohirrim hobbit1 hobbit2 hobbit3 gollum fellowship towers king".split(" "), showEras = true),
		),
	)

	private val wizardingWorld = Saga(
		id = "wizardingworld", name = "Le Monde des sorciers", heroKey = "hp1",
		titles = listOf(
			t("hp1", 2001, "Harry Potter and the Philosopher's Stone", "Harry Potter and the Sorcerer's Stone", "Harry Potter à l'école des sorciers", era = "1991"),
			t("hp2", 2002, "Harry Potter and the Chamber of Secrets", "Harry Potter et la Chambre des secrets", era = "1992"),
			t("hp3", 2004, "Harry Potter and the Prisoner of Azkaban", "Harry Potter et le Prisonnier d'Azkaban", era = "1993"),
			t("hp4", 2005, "Harry Potter and the Goblet of Fire", "Harry Potter et la Coupe de feu", era = "1994"),
			t("hp5", 2007, "Harry Potter and the Order of the Phoenix", "Harry Potter et l'Ordre du phénix", era = "1995"),
			t("hp6", 2009, "Harry Potter and the Half-Blood Prince", "Harry Potter et le Prince de sang-mêlé", era = "1996"),
			t("hp7", 2010, "Harry Potter and the Deathly Hallows: Part 1", "Harry Potter et les Reliques de la Mort : 1re partie", "Harry Potter et les Reliques de la Mort - Partie 1", era = "1997"),
			t("hp8", 2011, "Harry Potter and the Deathly Hallows: Part 2", "Harry Potter et les Reliques de la Mort : 2e partie", "Harry Potter et les Reliques de la Mort - Partie 2", era = "1998"),
			t("fb1", 2016, "Fantastic Beasts and Where to Find Them", "Les Animaux fantastiques", era = "1926"),
			t("fb2", 2018, "Fantastic Beasts: The Crimes of Grindelwald", "Les Animaux fantastiques : Les Crimes de Grindelwald", era = "1927"),
			t("fb3", 2022, "Fantastic Beasts: The Secrets of Dumbledore", "Les Animaux fantastiques : Les Secrets de Dumbledore", era = "1932"),
		),
		orders = listOf(
			release("hp1 hp2 hp3 hp4 hp5 hp6 hp7 hp8 fb1 fb2 fb3"),
			SagaOrder("story", "Histoire", "L'ordre des événements : les Animaux fantastiques, 65 ans avant Harry.",
				"fb1 fb2 fb3 hp1 hp2 hp3 hp4 hp5 hp6 hp7 hp8".split(" "), showEras = true),
		),
	)

	private val conjuring = Saga(
		id = "conjuring", name = "Conjuring", heroKey = "conjuring",
		titles = listOf(
			t("conjuring", 2013, "The Conjuring", "Conjuring : Les Dossiers Warren", era = "1971"),
			t("annabelle", 2014, "Annabelle", era = "1967"),
			t("conjuring2", 2016, "The Conjuring 2", "Conjuring 2 : Le Cas Enfield", era = "1977"),
			t("annabelle2", 2017, "Annabelle: Creation", "Annabelle 2 : La Création du mal", era = "1955"),
			t("nun", 2018, "The Nun", "La Nonne", era = "1952"),
			t("llorona", 2019, "The Curse of La Llorona", "La Malédiction de la Dame blanche", era = "1973"),
			t("annabelle3", 2019, "Annabelle Comes Home", "Annabelle : La Maison du mal", era = "1972"),
			t("conjuring3", 2021, "The Conjuring: The Devil Made Me Do It", "Conjuring 3 : Sous l'emprise du diable", era = "1981"),
			t("nun2", 2023, "The Nun II", "La Nonne : La Malédiction de Sainte-Lucie", era = "1956"),
			t("conjuring4", 2025, "The Conjuring: Last Rites", era = "1986"),
		),
		orders = listOf(
			release("conjuring annabelle conjuring2 annabelle2 nun llorona annabelle3 conjuring3 nun2 conjuring4"),
			SagaOrder("story", "Histoire", "L'ordre des événements, de 1952 à 1986.",
				"nun annabelle2 nun2 annabelle conjuring annabelle3 llorona conjuring2 conjuring3 conjuring4".split(" "), showEras = true),
		),
	)

	private val fastFurious = Saga(
		id = "fastfurious", name = "Fast & Furious", heroKey = "fast1",
		titles = listOf(
			t("fast1", 2001, "The Fast and the Furious", "Fast and Furious"),
			t("fast2", 2003, "2 Fast 2 Furious"),
			t("tokyo", 2006, "The Fast and the Furious: Tokyo Drift", "Fast and Furious: Tokyo Drift"),
			t("fast4", 2009, "Fast & Furious", "Fast & Furious 4"),
			t("fast5", 2011, "Fast Five", "Fast & Furious 5"),
			t("fast6", 2013, "Fast & Furious 6"),
			t("fast7", 2015, "Furious 7", "Fast & Furious 7"),
			t("fast8", 2017, "The Fate of the Furious", "Fast & Furious 8"),
			t("hobbsshaw", 2019, "Fast & Furious Presents: Hobbs & Shaw", "Fast & Furious : Hobbs & Shaw", "Hobbs & Shaw"),
			t("fast9", 2021, "F9", "Fast & Furious 9", "F9: The Fast Saga"),
			t("fastx", 2023, "Fast X", "Fast & Furious X"),
			t("fastforever", 2028, "Fast Forever", upcoming = "Mars 2028"),
		),
		orders = listOf(
			release("fast1 fast2 tokyo fast4 fast5 fast6 fast7 fast8 hobbsshaw fast9 fastx fastforever"),
			SagaOrder("story", "Histoire", "Tokyo Drift se passe en réalité entre le 6 et le 7.",
				"fast1 fast2 fast4 fast5 fast6 tokyo fast7 fast8 hobbsshaw fast9 fastx fastforever".split(" ")),
		),
	)

	private val monsterverse = Saga(
		id = "monsterverse", name = "Monsterverse", heroKey = "godzilla",
		titles = listOf(
			t("godzilla", 2014, "Godzilla", era = "2014"),
			t("skullisland", 2017, "Kong: Skull Island", era = "1973"),
			t("kotm", 2019, "Godzilla: King of the Monsters", "Godzilla II : Roi des monstres", era = "2019"),
			t("gvk", 2021, "Godzilla vs. Kong", "Godzilla vs Kong", era = "2024"),
			t("monarch", 2023, "Monarch: Legacy of Monsters", "Monarch : L'Héritage des monstres", era = "1950 ↔ 2015"),
			t("newempire", 2024, "Godzilla x Kong: The New Empire", "Godzilla x Kong : Le Nouvel Empire", era = "2027"),
			t("supernova", 2027, "Godzilla x Kong: Supernova", upcoming = "Mars 2027"),
		),
		orders = listOf(
			release("godzilla skullisland kotm gvk monarch newempire supernova"),
			SagaOrder("story", "Histoire", "L'ordre des événements : Kong dans les années 70 d'abord.",
				"skullisland godzilla monarch kotm gvk newempire supernova".split(" "), showEras = true),
		),
	)

	private val spiderMan = Saga(
		id = "spiderman", name = "Spider-Man", heroKey = "nowayhome",
		titles = listOf(
			t("raimi1", 2002, "Spider-Man", group = "Trilogie Sam Raimi"),
			t("raimi2", 2004, "Spider-Man 2", group = "Trilogie Sam Raimi"),
			t("raimi3", 2007, "Spider-Man 3", group = "Trilogie Sam Raimi"),
			t("amazing1", 2012, "The Amazing Spider-Man", group = "The Amazing Spider-Man"),
			t("amazing2", 2014, "The Amazing Spider-Man 2", "The Amazing Spider-Man : Le Destin d'un héros", group = "The Amazing Spider-Man"),
			t("homecoming", 2017, "Spider-Man: Homecoming", group = "Univers Marvel (MCU)"),
			t("farfromhome", 2019, "Spider-Man: Far From Home", group = "Univers Marvel (MCU)"),
			t("nowayhome", 2021, "Spider-Man: No Way Home", group = "Univers Marvel (MCU)"),
			t("brandnewday", 2026, "Spider-Man: Brand New Day", group = "Univers Marvel (MCU)"),
			t("venom1", 2018, "Venom", group = "Univers Venom"),
			t("venom2", 2021, "Venom: Let There Be Carnage", group = "Univers Venom"),
			t("venom3", 2024, "Venom: The Last Dance", group = "Univers Venom"),
			t("verse1", 2018, "Spider-Man: Into the Spider-Verse", "Spider-Man : New Generation", group = "Spider-Verse (animation)"),
			t("verse2", 2023, "Spider-Man: Across the Spider-Verse", group = "Spider-Verse (animation)"),
			t("verse3", 2027, "Spider-Man: Beyond the Spider-Verse", group = "Spider-Verse (animation)", upcoming = "Juin 2027"),
		),
		orders = listOf(
			SagaOrder("universes", "Par univers", "Un univers après l'autre. Les trois Spider-Man en prises de vues réelles se croisent dans No Way Home.",
				"raimi1 raimi2 raimi3 amazing1 amazing2 homecoming farfromhome nowayhome brandnewday venom1 venom2 venom3 verse1 verse2 verse3".split(" "), grouped = true),
			SagaOrder("nowayhome", "Avant No Way Home", "Les trois Spider-Man en prises de vues réelles, pour profiter pleinement de leur rencontre.",
				"raimi1 raimi2 raimi3 amazing1 amazing2 homecoming farfromhome nowayhome brandnewday".split(" "), grouped = true),
			release("raimi1 raimi2 raimi3 amazing1 amazing2 homecoming venom1 verse1 farfromhome venom2 nowayhome verse2 venom3 brandnewday verse3"),
		),
	)

	private val johnWick = Saga(
		id = "johnwick", name = "John Wick", heroKey = "jw1",
		titles = listOf(
			t("continental", 2023, "The Continental: From the World of John Wick", "The Continental", era = "Années 70"),
			t("jw1", 2014, "John Wick", era = "Chapitre 1"),
			t("jw2", 2017, "John Wick: Chapter 2", "John Wick : Chapitre 2", era = "Chapitre 2"),
			t("jw3", 2019, "John Wick: Chapter 3 - Parabellum", "John Wick : Parabellum", era = "Chapitre 3"),
			t("ballerina", 2025, "From the World of John Wick: Ballerina", "Ballerina", era = "Entre le 3 et le 4"),
			t("jw4", 2023, "John Wick: Chapter 4", "John Wick : Chapitre 4", era = "Chapitre 4"),
		),
		orders = listOf(
			release("jw1 jw2 jw3 jw4 continental ballerina"),
			SagaOrder("story", "Histoire", "L'ordre des événements : Ballerina se passe entre Parabellum et le Chapitre 4.",
				"continental jw1 jw2 jw3 ballerina jw4".split(" "), showEras = true),
		),
	)

	private val hungerGames = Saga(
		id = "hungergames", name = "Hunger Games", heroKey = "hg1",
		titles = listOf(
			t("ballad", 2023, "The Hunger Games: The Ballad of Songbirds & Snakes", "Hunger Games : La Ballade du serpent et de l'oiseau chanteur", era = "10e Hunger Games"),
			t("sunrise", 2026, "The Hunger Games: Sunrise on the Reaping", "Hunger Games : Lever de soleil sur la moisson", era = "50e Hunger Games"),
			t("hg1", 2012, "The Hunger Games", "Hunger Games", era = "74e Hunger Games"),
			t("hg2", 2013, "The Hunger Games: Catching Fire", "Hunger Games : L'Embrasement", era = "75e Hunger Games"),
			t("hg3", 2014, "The Hunger Games: Mockingjay - Part 1", "Hunger Games : La Révolte, partie 1", era = "La rébellion"),
			t("hg4", 2015, "The Hunger Games: Mockingjay - Part 2", "Hunger Games : La Révolte, partie 2", era = "La rébellion"),
		),
		orders = listOf(
			release("hg1 hg2 hg3 hg4 ballad sunrise"),
			SagaOrder("story", "Histoire", "L'ordre des événements : les deux préquelles, 64 et 24 ans avant Katniss.",
				"ballad sunrise hg1 hg2 hg3 hg4".split(" "), showEras = true),
		),
	)

	private val kingsman = Saga(
		id = "kingsman", name = "Kingsman", heroKey = "kingsman1",
		titles = listOf(
			t("kingsfirst", 2021, "The King's Man", "The King's Man : Première Mission", era = "1914"),
			t("kingsman1", 2015, "Kingsman: The Secret Service", "Kingsman : Services secrets", era = "2014"),
			t("kingsman2", 2017, "Kingsman: The Golden Circle", "Kingsman : Le Cercle d'or", era = "2015"),
		),
		orders = listOf(
			release("kingsman1 kingsman2 kingsfirst"),
			SagaOrder("story", "Histoire", "L'ordre des événements : la naissance de l'agence pendant la Première Guerre mondiale.",
				"kingsfirst kingsman1 kingsman2".split(" "), showEras = true),
		),
	)

	private val indianaJones = Saga(
		id = "indianajones", name = "Indiana Jones", heroKey = "raiders",
		titles = listOf(
			t("raiders", 1981, "Raiders of the Lost Ark", "Les Aventuriers de l'arche perdue", "Indiana Jones et les Aventuriers de l'arche perdue", era = "1936"),
			t("doom", 1984, "Indiana Jones and the Temple of Doom", "Indiana Jones et le Temple maudit", era = "1935"),
			t("crusade", 1989, "Indiana Jones and the Last Crusade", "Indiana Jones et la Dernière Croisade", era = "1938"),
			t("crystal", 2008, "Indiana Jones and the Kingdom of the Crystal Skull", "Indiana Jones et le Royaume du crâne de cristal", era = "1957"),
			t("dial", 2023, "Indiana Jones and the Dial of Destiny", "Indiana Jones et le Cadran de la destinée", era = "1969"),
		),
		orders = listOf(
			release("raiders doom crusade crystal dial"),
			SagaOrder("story", "Histoire", "L'ordre des événements : Le Temple maudit se passe un an avant Les Aventuriers.",
				"doom raiders crusade crystal dial".split(" "), showEras = true),
		),
	)

	private val transformers = Saga(
		id = "transformers", name = "Transformers", heroKey = "tf1",
		titles = listOf(
			t("tfone", 2024, "Transformers One", era = "Cybertron"),
			t("bumblebee", 2018, "Bumblebee", era = "1987"),
			t("beasts", 2023, "Transformers: Rise of the Beasts", "Transformers : Rise of the Beasts", era = "1994"),
			t("tf1", 2007, "Transformers", era = "2007"),
			t("tf2", 2009, "Transformers: Revenge of the Fallen", "Transformers 2 : La Revanche", era = "2009"),
			t("tf3", 2011, "Transformers: Dark of the Moon", "Transformers 3 : La Face cachée de la Lune", era = "2011"),
			t("tf4", 2014, "Transformers: Age of Extinction", "Transformers : L'Âge de l'extinction", era = "2014"),
			t("tf5", 2017, "Transformers: The Last Knight", era = "2017"),
		),
		orders = listOf(
			release("tf1 tf2 tf3 tf4 tf5 bumblebee beasts tfone"),
			SagaOrder("story", "Histoire", "L'ordre des événements : Cybertron, puis l'arrivée des Autobots sur Terre avant les films de Michael Bay.",
				"tfone bumblebee beasts tf1 tf2 tf3 tf4 tf5".split(" "), showEras = true),
		),
	)

	private val shrek = Saga(
		id = "shrek", name = "Shrek", heroKey = "shrek1",
		titles = listOf(
			t("puss1", 2011, "Puss in Boots", "Le Chat Potté", era = "Avant Shrek"),
			t("shrek1", 2001, "Shrek", era = "Shrek"),
			t("shrek2", 2004, "Shrek 2", era = "Shrek 2"),
			t("shrek3", 2007, "Shrek the Third", "Shrek le troisième", era = "Shrek 3"),
			t("shrek4", 2010, "Shrek Forever After", "Shrek 4 : Il était une fin", era = "Shrek 4"),
			t("puss2", 2022, "Puss in Boots: The Last Wish", "Le Chat Potté 2 : La Dernière Quête", era = "Après Shrek 4"),
			t("shrek5", 2027, "Shrek 5", era = "Shrek 5", upcoming = "Juin 2027"),
		),
		orders = listOf(
			release("shrek1 shrek2 shrek3 shrek4 puss1 puss2 shrek5"),
			SagaOrder("story", "Histoire", "L'ordre des événements : le Chat Potté avant sa rencontre avec Shrek.",
				"puss1 shrek1 shrek2 shrek3 shrek4 puss2 shrek5".split(" "), showEras = true),
		),
	)

	private val despicableMe = Saga(
		id = "despicableme", name = "Moi, moche et méchant", heroKey = "dm1",
		titles = listOf(
			t("minions1", 2015, "Minions", "Les Minions", era = "1968"),
			t("minions2", 2022, "Minions: The Rise of Gru", "Les Minions 2 : Il était une fois Gru", era = "1976"),
			t("minions3", 2026, "Minions 3", "Les Minions 3", era = "Jeunesse de Gru"),
			t("dm1", 2010, "Despicable Me", "Moi, moche et méchant", era = "Gru adulte"),
			t("dm2", 2013, "Despicable Me 2", "Moi, moche et méchant 2", era = "Gru adulte"),
			t("dm3", 2017, "Despicable Me 3", "Moi, moche et méchant 3", era = "Gru adulte"),
			t("dm4", 2024, "Despicable Me 4", "Moi, moche et méchant 4", era = "Gru adulte"),
		),
		orders = listOf(
			release("dm1 dm2 minions1 dm3 minions2 dm4 minions3"),
			SagaOrder("story", "Histoire", "L'ordre des événements : les Minions racontent la jeunesse de Gru.",
				"minions1 minions2 minions3 dm1 dm2 dm3 dm4".split(" "), showEras = true),
		),
	)

	val all = listOf(
		xMen, starWars, marvel, alien, middleEarth, wizardingWorld, conjuring, fastFurious, monsterverse,
		spiderMan, johnWick, hungerGames, kingsman, indianaJones, transformers, shrek, despicableMe,
	)

	fun byId(id: String) = all.firstOrNull { it.id == id }

	/** The saga a film or series belongs to, from its titles and year */
	fun findFor(name: String?, originalTitle: String?, year: Int?): Saga? {
		val names = listOfNotNull(name, originalTitle).map(SagaRepository::normalize).filter { it.isNotEmpty() }.toSet()
		if (names.isEmpty()) return null
		return all.firstOrNull { saga ->
			saga.titles.any { title ->
				(year == null || abs(year - title.year) <= 1) && title.titles.any { SagaRepository.normalize(it) in names }
			}
		}
	}
}
