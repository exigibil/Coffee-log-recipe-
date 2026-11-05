package com.example.data.seed

import com.example.data.local.entity.CoffeeEntity
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RoasterEntity
import com.example.data.local.relation.CoffeeWithRecipes

object SeedData {
    val COLOR_POOL = listOf(
        Triple("#4A3D2E", "#F4E8D8", "#8B6B3C"),
        Triple("#2E4A44", "#E0F4EE", "#3C8B7A"),
        Triple("#4A2E3D", "#F4E0EA", "#8B3C6B"),
        Triple("#3D4A2E", "#EEF4E0", "#6B8B3C"),
        Triple("#2E3D4A", "#E0EAF4", "#3C6B8B")
    )

    fun colorForRoaster(name: String, existingCount: Int): Triple<String, String, String> {
        return COLOR_POOL[existingCount % COLOR_POOL.size]
    }

    fun getInitialRoasters(): List<RoasterEntity> = listOf(
        RoasterEntity(name = "Unlabeled", bgHex = "#3D3D3D", textHex = "#E8E8E8", chipHex = "#6B6B6B", orderIndex = 0),
        RoasterEntity(name = "Dropshoot", bgHex = "#2E3D5A", textHex = "#E0E8F4", chipHex = "#3C5C8B", orderIndex = 1),
        RoasterEntity(name = "Guido", bgHex = "#3D4A3D", textHex = "#E8E4D8", chipHex = "#5C6B52", orderIndex = 2),
        RoasterEntity(name = "Mabo", bgHex = "#5A3A2E", textHex = "#F0E6D8", chipHex = "#8B5A3C", orderIndex = 3),
        RoasterEntity(name = "Corretto", bgHex = "#2E4A5A", textHex = "#E8F0F4", chipHex = "#3C7B8B", orderIndex = 4),
        RoasterEntity(name = "Manhattan", bgHex = "#4A3D5A", textHex = "#EDE4F4", chipHex = "#6B5C8B", orderIndex = 5),
        RoasterEntity(name = "Nomonym", bgHex = "#5A4A2E", textHex = "#F4EDE0", chipHex = "#8B7A3C", orderIndex = 6),
        RoasterEntity(name = "Sloane", bgHex = "#2E4A4A", textHex = "#E0F4F4", chipHex = "#3C8B8B", orderIndex = 7),
        RoasterEntity(name = "Pressco", bgHex = "#5A2E3D", textHex = "#F4E0E8", chipHex = "#8B3C5C", orderIndex = 8),
        RoasterEntity(name = "Olivo Coffee Culture", bgHex = "#4A5A2E", textHex = "#EEF4E0", chipHex = "#7A8B3C", orderIndex = 9),
        RoasterEntity(name = "Arusha", bgHex = "#5A4A3D", textHex = "#F4EEE4", chipHex = "#8B7060", orderIndex = 10),
        RoasterEntity(name = "Suno", bgHex = "#2E4A44", textHex = "#E0F4EE", chipHex = "#3C8B7A", orderIndex = 11),
        RoasterEntity(name = "Kintsu", bgHex = "#4A2E3D", textHex = "#F4E0EA", chipHex = "#8B3C6B", orderIndex = 12),
        RoasterEntity(name = "Maison du caffee", bgHex = "#3D4A2E", textHex = "#EEF4E0", chipHex = "#6B8B3C", orderIndex = 13),
        RoasterEntity(name = "Meron", bgHex = "#2E3D4A", textHex = "#E0EAF4", chipHex = "#3C6B8B", orderIndex = 14),
        RoasterEntity(name = "MaiMu", bgHex = "#5A3D2E", textHex = "#F4EDE0", chipHex = "#8B603C", orderIndex = 15)
    )

    fun getInitialCoffeesWithRecipes(): List<CoffeeWithRecipes> = rawInitialCoffeesWithRecipes.map { cwr ->
        cwr.copy(coffee = com.example.util.CoffeeDataScanner.scanAndNormalize(cwr.coffee))
    }

    private val rawInitialCoffeesWithRecipes = listOf(
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c1",
                roaster = "Guido",
                name = "Kenya Kagumo",
                origin = "Kenya · Kirinyaga, Central Highlands, 1600–1800m",
                process = "Washed",
                variety = "Batian, Ruiru 11, SL28, SL34",
                notes = "Almond, blackberry, pomegranate. Farm/grower: Mutira Farmers Co-operative."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c1-r1",
                    coffeeId = "c1",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "27",
                    grindSetting = "1.2 (card) / 1.7 (earlier note)",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c2",
                roaster = "Guido",
                name = "William Segura",
                origin = "Costa Rica · Tarrazu, 1750m",
                process = "Thermal Fermentation",
                variety = "Catuai",
                notes = "Cherry, currant. Farmer: William Segura."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c2-r1",
                    coffeeId = "c2",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "28",
                    grindSetting = "1.5",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c7",
                roaster = "Guido",
                name = "Idido",
                originCountry = "Ethiopia",
                originZone = "Yirgacheffe",
                farm = "Idido Washing Station",
                altitude = "2200m",
                origin = "Ethiopia · Yirgacheffe, Washing Station: Idido, 2200m",
                process = "Natural",
                variety = "Heirloom",
                notes = "White peach, cantaloupe, lemon jelly beans."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c7-r1",
                    coffeeId = "c7",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2 or 18.4",
                    yieldMl = "40",
                    time = "29",
                    grindSetting = "1.4 (or 2)",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c9",
                roaster = "Guido",
                name = "Kenya Kiambu",
                origin = "Kenya · Kiambu, 1600–1800m",
                process = "Washed",
                variety = "Batian, SL28, SL34, Ruiru 11",
                notes = "Currant, pomegranate, rose tea. Farm: Wamuguma."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c9-r1",
                    coffeeId = "c9",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.5",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "1.3",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c10",
                roaster = "Mabo",
                name = "Kagunyu",
                origin = "Kenya · Nyeri, 1500–1800m",
                process = "Washed",
                variety = "SL28, SL34",
                notes = "Blackcurrant, hibiscus, citrus, low body, high acidity, high sweetness. Washing Station: Kagunyu Wet Mill. Roast profile: Omni Light."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c10-r1",
                    coffeeId = "c10",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "1.2",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c12",
                roaster = "Guido",
                name = "Gerse",
                origin = "Ethiopia · Yirgacheffe, Gerse, 2050–2500m",
                process = "Natural",
                variety = "Heirloom",
                notes = "Strawberry, raspberry, nectarine. Grower: local farmers."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c12-r1",
                    coffeeId = "c12",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2 or 18.4",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "1.1 or 1.2",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c20",
                roaster = "Guido",
                name = "Bule Hora",
                origin = "Ethiopia · Oromia, Guji, 1850–2150m",
                process = "Washed",
                variety = "Badessa, Wolichu, Kudhume, 74110, 74158, 74112",
                notes = "Watermelon, chamomile, apricot. Grower: Gedeo & Oromo groups."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c20-r1",
                    coffeeId = "c20",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2 or 18.3",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "0.8, tested 1.1",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c21",
                roaster = "Guido",
                name = "Perla Negra",
                origin = "Costa Rica · Sabanilla de Alajuela, Central Valley, 1500m",
                process = "Natural",
                variety = "Caturra, Catuai",
                notes = "Vanilla, blackberry, dark chocolate. Processing Station: Las Lajas Micromill."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c21-r1",
                    coffeeId = "c21",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.4",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "0.9",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c23",
                roaster = "Guido",
                name = "Burundi Kanovera",
                origin = "Burundi · Bubanza, Musigati, 1650–1750m",
                process = "Washed",
                variety = "Bourbon",
                notes = "Cherry, oolong tea. Grower: Kanovera co-operative."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c23-r1",
                    coffeeId = "c23",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2 or 18.3",
                    yieldMl = "40",
                    time = "27",
                    grindSetting = "1.9",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c3",
                roaster = "Mabo",
                name = "Bench Maji",
                origin = "Ethiopia · Bench Maji, 1900–2000m",
                process = "Washed",
                variety = "Heirloom",
                notes = "Green tea, apricot, high body, high sweetness"
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c3-r1",
                    coffeeId = "c3",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "27",
                    grindSetting = "1.2",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c4",
                roaster = "Mabo",
                name = "Nazimu (Abamecha)",
                origin = "Ethiopia",
                process = "Honey",
                variety = "Heirloom",
                notes = "Apricot, pear, orange (past feature lot)"
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c4-r1",
                    coffeeId = "c4",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "33",
                    grindSetting = "2.1",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c5",
                roaster = "Mabo",
                name = "El Eden",
                origin = "Peru · La Palestina, near Ecuador border, 1620–1920m",
                process = "Washed, double semi-anaerobic fermentation",
                variety = "",
                notes = "Clean, complex profile."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c5-r1",
                    coffeeId = "c5",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "28",
                    grindSetting = "1.3",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c6",
                roaster = "Mabo",
                name = "Addis",
                origin = "Ethiopia",
                process = "—",
                variety = "",
                notes = ""
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c6-r1",
                    coffeeId = "c6",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "33",
                    grindSetting = "1.3",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c8",
                roaster = "Mabo",
                name = "Condor Project",
                origin = "Colombia · Tolima/Huila, 1650–1900m",
                process = "Washed",
                variety = "Caturra, Castillo",
                notes = "Vanilla, caramel, orange, mandarin, high body"
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c8-r1",
                    coffeeId = "c8",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "35",
                    grindSetting = "1.1",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c11",
                roaster = "Guido",
                name = "La Prosperidad",
                origin = "Peru · San Ignacio, Cajamarca, 1700–1950m (Vision line)",
                process = "Extended Fermentation",
                variety = "Geisha (Gesha)",
                notes = "Jasmine, apricot, white tea. Grower: La Prosperidad Co-operative."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c11-r1",
                    coffeeId = "c11",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.4 or 18.5",
                    yieldMl = "40",
                    time = "26–28",
                    grindSetting = "0.4–0.6",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c13",
                roaster = "Nomonym",
                name = "Volcán Azul, Alejo Castro",
                origin = "Costa Rica · Poás Volcano, Central Valley, 1600m",
                process = "Natural",
                variety = "Geisha (Gesha)",
                notes = "Blood orange, begonia, white tea. Farm: Volcán Azul (Kahle family)."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c13-r1",
                    coffeeId = "c13",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.3 or 18.4",
                    yieldMl = "38",
                    time = "—",
                    grindSetting = "0.9",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c14",
                roaster = "Mabo",
                name = "La Prada",
                origin = "Colombia",
                process = "—",
                variety = "Geisha (Gesha)",
                notes = ""
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c14-r1",
                    coffeeId = "c14",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "1.2",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c15",
                roaster = "Mabo",
                name = "Miramundo",
                origin = "Guatemala",
                process = "—",
                variety = "Pacamara",
                notes = "Big body, chocolate, red fruit"
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c15-r1",
                    coffeeId = "c15",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.4 or 18.2",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "1.4",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c16",
                roaster = "Mabo",
                name = "Awata Mesina",
                origin = "Ethiopia · Guji Adola, 1800–1900m",
                process = "Natural",
                variety = "Heirloom",
                notes = "Apricot, rose, bergamot, dried strawberry, mango, jasmine, honey"
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c16-r1",
                    coffeeId = "c16",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.4 or 18.2",
                    yieldMl = "40",
                    time = "28",
                    grindSetting = "1.2",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c17",
                roaster = "Corretto",
                name = "Brunca",
                origin = "Costa Rica · Brunca",
                process = "—",
                variety = "",
                notes = ""
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c17-r1",
                    coffeeId = "c17",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.4 or 18.2",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "0.6",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c18",
                roaster = "Guido",
                name = "Yirgacheffe, Halo Beriti",
                origin = "Ethiopia · Yirgacheffe",
                process = "Washed",
                variety = "",
                notes = "Jasmine, lemon, bergamot, very clean acidity"
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c18-r1",
                    coffeeId = "c18",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.3 or 18.4",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "0.6",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c19",
                roaster = "Sloane",
                name = "Kindeng",
                origin = "Papua New Guinea · Jikawa, Western Highlands, 1520–1770m",
                process = "Natural",
                variety = "Arusha, Bourbon, Typica",
                notes = "Baked berries, raisins, molasses, milk candy, heavy body. Farm/Producer: Kindeng Dry Mill."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c19-r1",
                    coffeeId = "c19",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2 or 18.3",
                    yieldMl = "40",
                    time = "27",
                    grindSetting = "0.8",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c22",
                roaster = "Manhattan",
                name = "Janson 442",
                origin = "Panama · Volcán, Chiriquí",
                process = "Washed",
                variety = "Geisha (Gesha)",
                notes = "Lavender, violets, citron, juicy round mouthfeel. Producer: The Janson Family."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c22-r1",
                    coffeeId = "c22",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.3",
                    yieldMl = "41",
                    time = "—",
                    grindSetting = "0.8",
                    roast = "light, filter",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c24",
                roaster = "Manhattan",
                name = "Rodolfo Ruffatti",
                origin = "El Salvador · Finca El Salvador, Santa Ana, ~1650m",
                process = "—",
                variety = "",
                notes = ""
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c24-r1",
                    coffeeId = "c24",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "27",
                    grindSetting = "1.4 or 1.5",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c25",
                roaster = "Guido",
                name = "Tesalia Teruel",
                origin = "Colombia · Huila, 1600–1750m",
                process = "Washed",
                variety = "Tabi, Castillo, Caturra",
                notes = "Pecan, marzipan, mandarine. Producer: small local producers."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c25-r1",
                    coffeeId = "c25",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "24–25",
                    grindSetting = "—",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c26",
                roaster = "Guido",
                name = "Bali Karana",
                origin = "Indonesia · Kintamani, 1200m",
                process = "Natural",
                variety = "S795, Kartika",
                notes = "Orange blossom, mango, passion fruit."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c26-r1",
                    coffeeId = "c26",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "0.7",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c27",
                roaster = "Guido",
                name = "San Ignacio",
                origin = "Peru · La Coipa district, 1750–2000m",
                process = "Washed",
                variety = "Catuai, Pache, Caturra",
                notes = "Caramel, chocolate cookie, linden. Farm: La Coipa."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c27-r1",
                    coffeeId = "c27",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "0.7",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c28",
                roaster = "Guido",
                name = "Kercha",
                origin = "Ethiopia · Guji, 1900–2050m",
                process = "Natural/Dry",
                variety = "Heirloom",
                notes = "Orange, red wine, caramel. Grower: Small Holder Farmers."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c28-r1",
                    coffeeId = "c28",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "2.2–2.5",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c29",
                roaster = "Guido",
                name = "Koke Shalaye",
                origin = "Ethiopia · Yirgacheffe, Koke Shalaye, 1973m (Vision, 200g)",
                process = "Super Natural",
                variety = "Heirloom",
                notes = "Raspberry, strawberry, honey. Washing Station: Tellia CWS."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c29-r1",
                    coffeeId = "c29",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.5",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "2.25",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c30",
                roaster = "Guido",
                name = "Gure Kesso",
                origin = "Ethiopia · Gera, Jimma, 2100–2150m",
                process = "Washed",
                variety = "Predominantly JARC 74112",
                notes = "Chamomile, clementine, yogurt cake."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c30-r1",
                    coffeeId = "c30",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "2.15",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c31",
                roaster = "Guido",
                name = "Nesru",
                origin = "Ethiopia · Jimma, Oromia, 1950–2000m",
                process = "Natural",
                variety = "JARC 74110",
                notes = "Raspberry, fig, candied mango. Farmer: Nesru Aba Nura."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c31-r1",
                    coffeeId = "c31",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "2",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c32",
                roaster = "Guido",
                name = "Daniel Chilcon",
                origin = "Peru · El Diamante, San José de Lourdes, Cajamarca, 1700–1900m",
                process = "Washed",
                variety = "Caturra",
                notes = "Black honey, molasses, mango. Farmer: Daniel Chilcon."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c32-r1",
                    coffeeId = "c32",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.4",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "1.5, with sita",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c33",
                roaster = "Guido",
                name = "Perfiles",
                origin = "Peru · Chirinos, Cajamarca, 1900–2050m",
                process = "Natural/Dry",
                variety = "Bourbon, Caturra",
                notes = "Pomelo, apricot, dark cherry. Grower: Perfiles co-operative."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c33-r1",
                    coffeeId = "c33",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.3",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "1.2",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c34",
                roaster = "Guido",
                name = "Getuya",
                origin = "Kenya · Kirinyaga, 1540m",
                process = "Washed",
                variety = "Batian, SL28, SL34, Ruiru 11",
                notes = "Toffee, green grape, orange. Farm: Getuya."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c34-r1",
                    coffeeId = "c34",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.3",
                    yieldMl = "40",
                    time = "12–18",
                    grindSetting = "2.13, with sita",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c35",
                roaster = "Guido",
                name = "Diego Bermudez",
                origin = "Colombia · El Tambo, Cauca, 1700–1950m (Vision, 200g)",
                process = "Washed w/ Thermal Shock",
                variety = "Castillo",
                notes = "Raspberry, grenadine, strawberry. Farmer: Diego Bermudez."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c35-r1",
                    coffeeId = "c35",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "6.5",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c36",
                roaster = "Guido",
                name = "Las Garzas",
                origin = "Colombia · Planadas, Tolima, 1700–2000m",
                process = "Natural",
                variety = "Castillo, Caturra, Colombia",
                notes = "Tangerine, crème brûlée, elderflower. Grower: Small Holder Farmers."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c36-r1",
                    coffeeId = "c36",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "—",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c37",
                roaster = "Guido",
                name = "Kabira",
                origin = "Ethiopia · Agaro, Jimma, 2000–2100m",
                process = "Natural",
                variety = "Heirloom, 74110, 74112",
                notes = "Grapefruit, raspberry, linden. Farm: Kabira."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c37-r1",
                    coffeeId = "c37",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "2.2–2.4",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c38",
                roaster = "Guido",
                name = "Manos Juntas",
                origin = "Colombia · Cauca, 1400–2000m",
                process = "Natural",
                variety = "Castillo",
                notes = "Eucalyptus, fig, walnut. Processing Station: Manos Juntas Micromill."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c38-r1",
                    coffeeId = "c38",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "1.3, with sita",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c39",
                roaster = "Guido",
                name = "Putra Gayo",
                origin = "Indonesia · Aceh, Sumatra, 1400–1650m",
                process = "Natural",
                variety = "Ateng, Bor Bor, Catimor, Timor",
                notes = "Kiwi, lavender, dried blueberry. Producer: Putra Gayo Mill."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c39-r1",
                    coffeeId = "c39",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.5",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "2.5",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c40",
                roaster = "Guido",
                name = "Kindeng (Kegwa Mill)",
                origin = "Papua New Guinea · Western Highlands, 1520–1770m",
                process = "Natural",
                variety = "Arusha, Bourbon, Typica",
                notes = "Goji, Skittles, kiwi. Processing Station: Kegwa Mill."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c40-r1",
                    coffeeId = "c40",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2 or 18.3",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "0.8",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c41",
                roaster = "Guido",
                name = "El Encanto Gesha",
                origin = "Colombia · Pitalito, Huila, 1650m (Vision, 200g)",
                process = "Natural",
                variety = "Geisha (Gesha)",
                notes = "Candy, raspberry, ganache. Farm: El Encanto."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c41-r1",
                    coffeeId = "c41",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "29 or 35",
                    grindSetting = "2.5–2.75",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c42",
                roaster = "Pressco",
                name = "Etiopia Bogalech",
                originCountry = "Ethiopia",
                originZone = "Bogalech",
                farm = "",
                altitude = "2200m",
                origin = "Ethiopia · Bogalech, 2200m",
                process = "Natural",
                variety = "74110, 74112",
                notes = "Apricot, orange, coconut."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c42-r1",
                    coffeeId = "c42",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "2.2 or 2.6",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c43",
                roaster = "Pressco",
                name = "Etiopia Idido",
                originCountry = "Ethiopia",
                originZone = "Idido",
                farm = "",
                altitude = "2050m",
                origin = "Ethiopia · Idido, 2050m",
                process = "Anaerobic Natural",
                variety = "Heirloom",
                notes = "Blueberry, mango, cherries."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c43-r1",
                    coffeeId = "c43",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.4",
                    yieldMl = "40",
                    time = "—",
                    grindSetting = "1.3 or 1.5",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c44",
                roaster = "Meron",
                name = "Panama Don Pepe",
                origin = "Panama · Volcán Barú, 1900m",
                process = "Washed",
                variety = "Catuai",
                notes = "Citrus, honey, floral, tropical fruit. Producer: Don Pepe Estate. Cup score 85–88."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c44-r1",
                    coffeeId = "c44",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "28",
                    grindSetting = "1.7 or 1.8",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c45",
                roaster = "Maison du caffee",
                name = "Columbia Supremo, EP Cauca Popayán",
                origin = "Colombia · Cauca, 1400–1800m",
                process = "Washed",
                variety = "Caturra",
                notes = "Black tea, dark chocolate, red cherries, cloves, tobacco. Medium acidity."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c45-r1",
                    coffeeId = "c45",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "28",
                    grindSetting = "3–3.6",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c46",
                roaster = "Kintsu",
                name = "Peru Gesha, Las Pirias, Chirinos",
                origin = "Peru · Las Pirias, Chirinos",
                process = "Washed",
                variety = "Geisha (Gesha)",
                notes = "Jasmine, tangerine, peach, bergamot. Farm/Producer: Eli Espinoza."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c46-r1",
                    coffeeId = "c46",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "—",
                    yieldMl = "40",
                    time = "22–30",
                    grindSetting = "1.1–1.2",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c47",
                roaster = "Sloane",
                name = "Colombia La Cristalina",
                origin = "Colombia · Caldas, 1650m",
                process = "Natural",
                variety = "Bourbon",
                notes = "Violets, vanilla, raspberry, blood orange, molasses. Farm: La Cristalina. Producer: Luis Jose Valdes."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c47-r1",
                    coffeeId = "c47",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "—",
                    yieldMl = "—",
                    time = "—",
                    grindSetting = "1.8",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c48",
                roaster = "Suno",
                name = "Gedeb Lalesa",
                origin = "Ethiopia · Gedeb, Gedeo, 2200masl",
                process = "Heirloom Natural",
                variety = "Heirloom",
                notes = "Coconut, bergamot, stone fruit, red fruit, grapefruit. Producer: Lalesa drying station, Ephtah Speciality Coffee. Harvested 2025."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c48-r1",
                    coffeeId = "c48",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "—",
                    time = "23 or 31",
                    grindSetting = "6.25 or 6.6",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c49",
                roaster = "Olivo Coffee Culture",
                name = "Tima Shakiso",
                origin = "Ethiopia · Hangadhi, Shakiso, 2000–2150m",
                process = "Natural",
                variety = "JARO varieties, Local Landraces",
                notes = "Milk chocolate, rose, strawberries. Harvest Oct–Jan."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c49-r1",
                    coffeeId = "c49",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.5",
                    yieldMl = "—",
                    time = "—",
                    grindSetting = "2.7, sita 17-18",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c50",
                roaster = "Olivo Coffee Culture",
                name = "Imbalu",
                origin = "Uganda · Mbale, Mount Elgon, 1800–2200m",
                process = "Natural",
                variety = "Nyasaland, SL14, SL28",
                notes = "Blood orange, muscovado sugar. Harvest Oct–Nov."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c50-r1",
                    coffeeId = "c50",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "27–30",
                    grindSetting = "5.15–5",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c51",
                roaster = "Dropshoot",
                name = "Costa Rica Volcancito, Alejo Castro",
                origin = "Costa Rica · Volcán Azul, 1500m (Discovery line)",
                process = "Natural",
                variety = "Caturra",
                notes = "Chocolate, ripe apple, caramel, honey. Score 85.25. Farmer: Alejo Castro Kahle."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c51-r1",
                    coffeeId = "c51",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "28",
                    grindSetting = "4.25",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c52",
                roaster = "Dropshoot",
                name = "Guatemala, Finca Las Brisas",
                originCountry = "Guatemala",
                originZone = "Finca Las Brisas",
                farm = "Finca Las Brisas",
                altitude = "1700m",
                origin = "Guatemala · Finca Las Brisas, 1700m",
                process = "Washed",
                variety = "Pache, Catuai",
                notes = "Plum, chocolate, pecan. Score 84.50. Farmer: Marvin Carias."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c52-r1",
                    coffeeId = "c52",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "30–35",
                    grindSetting = "4.25–4.5",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c53",
                roaster = "Dropshoot",
                name = "Etiopia Kafa",
                originCountry = "Ethiopia",
                originZone = "Kafa",
                farm = "Israel Degfa",
                altitude = "2000–2200m",
                origin = "Ethiopia · Kafa, 2000–2200m",
                process = "Natural",
                variety = "Heirloom",
                notes = "Nectarine, cherries, caramel, milk chocolate. Score ~85. Farmer: Israel Degfa."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c53-r1",
                    coffeeId = "c53",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "26–27",
                    grindSetting = "5.5–6",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c54",
                roaster = "Arusha",
                name = "Tanzania Acacia",
                origin = "Tanzania · Karatu, 1750–1900m",
                process = "Natural",
                variety = "Kent",
                notes = "Apple, black cherries, chocolate with strawberries. Farmer: Leon Christianakis. Farm: Acacia Hills."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c54-r1",
                    coffeeId = "c54",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "—",
                    time = "—",
                    grindSetting = "2",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c55",
                roaster = "Arusha",
                name = "Mexic Monte Azul",
                origin = "Mexico · Veracruz, 1100–1400m",
                process = "Natural",
                variety = "Bourbon, Caturra, Mundo Novo",
                notes = "Crème brûlée, milk chocolate, caramel, pecans. Farm: Monte Azul."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c55-r1",
                    coffeeId = "c55",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "28",
                    grindSetting = "5.5",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c56",
                roaster = "Arusha",
                name = "Honduras Matazano",
                origin = "Honduras · Montecillos, 1450–1600m",
                process = "Natural, dried",
                variety = "Icafe-90, Catuai",
                notes = "Mango, cantaloupe, black gooseberries. Farmer: Mario Samuel Mejía Rodríguez."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c56-r1",
                    coffeeId = "c56",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "32",
                    grindSetting = "1.3",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c57",
                roaster = "Arusha",
                name = "Rwanda Musozi",
                origin = "Rwanda · Gaseke, Rwamatamu's Mbare, 1790–2000m",
                process = "Natural",
                variety = "Bourbon",
                notes = "Strawberry, pomelo, black tea, red apple."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c57-r1",
                    coffeeId = "c57",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "23 or 32",
                    grindSetting = "6",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c58",
                roaster = "Arusha",
                name = "Etiopia Niguse",
                origin = "Ethiopia · Yirgacheffe, Jilo, 2150m",
                process = "Natural",
                variety = "",
                notes = "Nectarine, almonds, green tea, jasmine. Farm: Niguse."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c58-r1",
                    coffeeId = "c58",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "27–29",
                    grindSetting = "1.8–1.9",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c59",
                roaster = "Arusha",
                name = "El Salvador Jasper",
                origin = "El Salvador · Los Pirineos, 1300–1600m",
                process = "Natural",
                variety = "Bourbon",
                notes = "Raspberry, strawberry chocolate, cherry jam, orange blossom. Project Origin coordinated by Gaspi Sostric."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c59-r1",
                    coffeeId = "c59",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "28",
                    grindSetting = "0.5",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c60",
                roaster = "Arusha",
                name = "El Salvador Acalem",
                origin = "El Salvador · Morazán, Jocoaitique, 1200m",
                process = "Natural",
                variety = "Cuscatleco",
                notes = "Melissa, grapefruit, hambe, cuscuta. Farm: Acalem."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c60-r1",
                    coffeeId = "c60",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "40",
                    time = "28",
                    grindSetting = "2.5",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "c61",
                roaster = "Arusha",
                name = "Etiopia Hambela",
                origin = "Ethiopia · Gedeo, district Hambela, 2000–2300m",
                process = "Natural/dry",
                variety = "Heirloom",
                notes = "Chamomile, green tea, apricot, strawberries."
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "c61-r1",
                    coffeeId = "c61",
                    grinder = "Mignon Specialita",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "Lelit Anna",
                    dose = "18.2",
                    yieldMl = "—",
                    time = "—",
                    grindSetting = "2.1",
                    roast = "Espresso",
                    orderIndex = 0
                )
            )
        ),
    )
}
