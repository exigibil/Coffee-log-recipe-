package com.example.data.atlas

/**
 * Verified specialty coffee knowledge rewritten educationally to avoid copyright issues
 * while acknowledging the definitive source: The World Atlas of Coffee by James Hoffmann.
 */
object WorldAtlasOfCoffeeRepository {

    val VARIETIES: List<AtlasVariety> = listOf(
        AtlasVariety(
            name = "Heirloom (Ethiopian Landraces)",
            species = "Coffea arabica",
            origin = "Ethiopia (birthplace of Coffea arabica, wild montane rainforests)",
            lineage = "Ancient wild forest landraces and JARC accessions (e.g. 74110, 74112, 74140, Kurume, Dega)",
            description = "For decades, specialty coffee has used 'Ethiopian Heirloom' as an umbrella term for thousands of indigenous wild forest varieties and regional garden selections cultivated by smallholder farmers. In reality, Ethiopia harbors thousands of genetically distinct native Arabica types. The Jimma Agricultural Research Center (JARC) has cataloged disease-resistant, high-cup-quality accessions (such as the famed 74110 and 74112 strains selected from Metu-Bishari forests). Modern specialty roasters celebrate these ancient landraces for their unrivaled floral perfume, delicate tea-like body, and complex stone-fruit elegance.",
            cupProfile = "Intensely floral (jasmine, bergamot, orange blossom), white peach, apricot, sparkling citrus acidity, and delicate black-tea clarity.",
            leafRustResistance = "Variable (Vast genetic pool provides natural resilience; selected JARC lines offer CBD and rust resistance)",
            yield = "Variable",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "Typica",
            species = "Coffea arabica",
            origin = "Southwestern Ethiopia & Yemen (introduced globally by the Dutch via Java and Amsterdam botanic gardens)",
            lineage = "The ancestral Arabica baseline from which almost all early commercial cultivars evolved",
            description = "The foundational variety of the global coffee trade. Typica trees are tall, open, and conical with long lateral branches. While it produces moderate to low yields and is vulnerable to leaf rust and diseases, it is celebrated for pristine cup elegance.",
            cupProfile = "Exceptional sweetness, clean cup, refined citric acidity, and delicate floral jasmine aromatics.",
            leafRustResistance = "Low (Highly susceptible)",
            yield = "Low",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "Bourbon",
            species = "Coffea arabica",
            origin = "Île Bourbon (La Réunion), an island east of Madagascar",
            lineage = "Natural spontaneous mutation of Typica cultivated by French missionaries in the early 1700s",
            description = "A renowned natural mutation yielding 20-30% more fruit than Typica. Features broad leaves with ruffled margins and dense fruit clusters. Requires attentive pruning and soil care.",
            cupProfile = "Prized worldwide for rich caramel sweetness, round velvety body, and balanced malic/citric acidity.",
            leafRustResistance = "Low (Susceptible to rust and nematodes)",
            yield = "Medium",
            cherryColor = "Red, Yellow, or Orange/Pink"
        ),
        AtlasVariety(
            name = "Geisha (Gesha)",
            species = "Coffea arabica",
            origin = "Gesha mountain region of southwestern Ethiopia (collected 1931, brought to Costa Rica then Panama)",
            lineage = "Wild Ethiopian landrace accessions",
            description = "Catapulted to global fame at the 2004 Best of Panama auction. Distinctive slender trees with elongated leaves and elongated seeds that thrive on high-elevation volcanic mountainsides.",
            cupProfile = "Intensely aromatic: jasmine, bergamot, orange blossom, lemongrass, white peach, and tea-like floral clarity.",
            leafRustResistance = "Moderate to select strains",
            yield = "Low",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "Caturra",
            species = "Coffea arabica",
            origin = "Serra do Caparaó, Brazil (discovered in 1937)",
            lineage = "Single-gene compact dwarf mutation of Bourbon",
            description = "A natural dwarf mutation that revolutionized farming by allowing denser planting and easy hand harvesting. Common across Central America and Colombia.",
            cupProfile = "Bright, crisp citrus acidity, medium body, sweet panela sugar and lemon blossom.",
            leafRustResistance = "Low",
            yield = "High (requires adequate fertilization)",
            cherryColor = "Red or Yellow"
        ),
        AtlasVariety(
            name = "Catuai",
            species = "Coffea arabica",
            origin = "Campinas, Brazil (bred by Instituto Agronômico de Campinas, released 1972)",
            lineage = "Deliberate hybrid between Caturra and Mundo Novo",
            description = "Combines the compact stature of Caturra with the vigor and high productivity of Mundo Novo. Cherries cling firmly to branches, resisting high winds and heavy rainfall.",
            cupProfile = "Approachably sweet, roasted hazelnut, cocoa, toffee, and balanced citrus notes.",
            leafRustResistance = "Low",
            yield = "Very High",
            cherryColor = "Red or Yellow"
        ),
        AtlasVariety(
            name = "Mundo Novo",
            species = "Coffea arabica",
            origin = "Mundo Novo, São Paulo, Brazil (1943)",
            lineage = "Natural spontaneous cross between Typica (Sumatra) and Red Bourbon",
            description = "A robust, tall tree with deep root systems capable of withstanding strong winds. Extensively planted across Brazil.",
            cupProfile = "Sweet milk chocolate, roasted almond, heavy mouthfeel, and low-to-medium acidity.",
            leafRustResistance = "Low",
            yield = "High",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "Maragogype",
            species = "Coffea arabica",
            origin = "Maragogipe, Bahia, Brazil (1870)",
            lineage = "Spontaneous dominant gigantism mutation of Typica",
            description = "Famous 'elephant bean' characterized by giant leaves, large blossoms, and enormous seeds.",
            cupProfile = "Mellow acidity, heavy mouthfeel, woodsy spice, dried dark fruit, and cocoa.",
            leafRustResistance = "Low",
            yield = "Very Low",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "Pacamara",
            species = "Coffea arabica",
            origin = "El Salvador (ISIC genetic selection, 1958)",
            lineage = "Hybrid of Pacas (dwarf Bourbon mutation) and Maragogype (giant Typica mutation)",
            description = "Developed over 30 years of breeding in El Salvador. Combines the giant bean size of Maragogype with the compact yield of Pacas.",
            cupProfile = "Dynamic flavor spectrum: tropical fruits, ripe stone fruit, chocolate, savory umami, and sweet rosemary.",
            leafRustResistance = "Low",
            yield = "Medium to High",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "SL-28",
            species = "Coffea arabica",
            origin = "Kenya (selected by Scott Agricultural Laboratories in 1935)",
            lineage = "Selected from a drought-resistant drought-hardy strain from Tanzania",
            description = "The defining cultivar of Kenyan specialty coffee. Broad bronze-tipped leaves and notable drought tolerance. Thrives at high elevations.",
            cupProfile = "Vibrant blackcurrant, cassis, sparkling phosphoric acidity, and juicy berry sweetness.",
            leafRustResistance = "Low",
            yield = "Medium",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "SL-34",
            species = "Coffea arabica",
            origin = "Kenya (selected by Scott Agricultural Laboratories)",
            lineage = "French Mission Bourbon selection from Kabete, Kenya",
            description = "Tall tree adapted to high rainfall and high altitudes in the Kenyan central highlands.",
            cupProfile = "Deep dark cherry, plum, syrupy body, and sparkling citric acidity.",
            leafRustResistance = "Low",
            yield = "High at high altitudes",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "Pacas",
            species = "Coffea arabica",
            origin = "Santa Ana, El Salvador (discovered in 1949 by the Pacas family)",
            lineage = "Natural dwarf mutation of Bourbon",
            description = "Compact tree adapted to steep volcanic terrain and wind. Makes up around a quarter of El Salvador's crops.",
            cupProfile = "Sweet stone fruit, milk chocolate, and gentle citric acidity.",
            leafRustResistance = "Low",
            yield = "Medium to High",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "Villa Sarchi",
            species = "Coffea arabica",
            origin = "Sarchí, Alajuela, Costa Rica (1950s)",
            lineage = "Natural dwarf mutation of Bourbon",
            description = "Compact dwarf tree with lateral branches angled at 45 degrees, ideal for windy high-altitude valleys.",
            cupProfile = "Vibrant fruit acidity, crisp red apple, sweet plum, and refined floral tones.",
            leafRustResistance = "Low",
            yield = "Medium",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "Castillo",
            species = "Coffea arabica",
            origin = "Chinchiná, Caldas, Colombia (Cenicafé, released 2005)",
            lineage = "Pedigree line from Caturra x Timor Hybrid (Híbrido de Timor)",
            description = "Bred by Colombia's Cenicafé to provide strong resistance to Coffee Leaf Rust (Roya). Now the leading variety across Colombia.",
            cupProfile = "Sweet cane sugar (panela), red apple, cocoa, and juicy acidity at high elevations.",
            leafRustResistance = "High (Resistant to Leaf Rust and CBD)",
            yield = "Very High",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "S795",
            species = "Coffea arabica",
            origin = "Balehonnur, Karnataka, India (CCRI, 1940s)",
            lineage = "Cross between Kent (Typica selection) and Coffea canephora",
            description = "Pioneering rust-resistant cultivar widely cultivated across India and Indonesia.",
            cupProfile = "Syrupy body, dark baker's cocoa, brown spices, nutmeg, and mild acidity.",
            leafRustResistance = "Moderate",
            yield = "High",
            cherryColor = "Red"
        )
    )

    val PROCESSING_METHODS: List<AtlasProcessingMethod> = listOf(
        AtlasProcessingMethod(
            name = "Natural (Dry) Process",
            alternativeNames = listOf("Dry Process", "Sun-Dried"),
            description = "The oldest, traditional post-harvest processing method. Ripe cherries are harvested and spread directly on patios or raised African beds to dry whole without stripping the skin or pulp.",
            keySteps = listOf(
                "Selective picking of ripe cherries",
                "Spread on raised beds or clean concrete patios",
                "Turned continuously every 30-60 minutes to prevent uneven fermentation or mold",
                "Dried for 2 to 4 weeks until moisture reaches 10-12%",
                "Mechanically hulled to remove dried husk and parchment together"
            ),
            flavorProfile = "Heavy, syrupy body, boozy sweetness, blueberry, dried strawberry, and lower perceived acidity.",
            waterUsage = "Near Zero",
            riskLevel = "High (Requires constant monitoring to prevent mold)"
        ),
        AtlasProcessingMethod(
            name = "Washed (Wet) Process",
            alternativeNames = listOf("Wet Process", "Fully Washed"),
            description = "Designed for flavor clarity and risk reduction. Outer skin and pulp are mechanically removed, and remaining sticky pectin mucilage is broken down in fermentation tanks before washing and drying.",
            keySteps = listOf(
                "Floated in water tanks to separate low-density defects",
                "Depulped mechanically to strip outer skin",
                "Fermented in water tanks for 12-36 hours to loosen mucilage",
                "Rinsed in fresh washing channels until parchment is squeaky clean",
                "Dried on patios or raised drying racks to 10-12% moisture"
            ),
            flavorProfile = "Clean, vibrant acidity, sparkling floral notes, crisp citrus, and high terroir transparency.",
            waterUsage = "Moderate to High",
            riskLevel = "Low to Medium"
        ),
        AtlasProcessingMethod(
            name = "Honey / Pulped Natural",
            alternativeNames = listOf("Pulped Natural", "Miel", "Yellow/Red/Black Honey"),
            description = "Pioneered in Brazil and refined in Costa Rica. The skin is depulped, but calibrated amounts of sweet pectin mucilage (honey) are intentionally left on the parchment during drying.",
            keySteps = listOf(
                "Depulped using eco-pulpers adjusted for remaining mucilage percentage",
                "Yellow Honey: 25% mucilage left; dried in open sun (fast drying)",
                "Red Honey: 50% mucilage left; dried under shaded drying racks (12-15 days)",
                "Black Honey: 100% mucilage left; turned slowly under heavy shade (2-3 weeks)",
                "Slowly dried until parchment reaches stable 10-12% moisture"
            ),
            flavorProfile = "Honeyed sweetness, stone fruit (apricot, peach), round velvety body, and balanced acidity.",
            waterUsage = "Low",
            riskLevel = "Medium"
        ),
        AtlasProcessingMethod(
            name = "Giling Basah (Wet-Hulled)",
            alternativeNames = listOf("Wet-Hulled", "Sumatran Method"),
            description = "An indigenous Indonesian technique developed for humid, rainy climates. Parchment is hulled off the bean while still wet and soft (30-50% moisture).",
            keySteps = listOf(
                "Cherries depulped locally by smallholders",
                "Fermented overnight in woven sacks to loosen pulp",
                "Rinsed and dried for 1-2 days to 30-50% moisture",
                "Mechanically stripped of parchment while wet (beans turn deep jade blue)",
                "Naked green coffee beans dried on patios to final moisture"
            ),
            flavorProfile = "Earthy, cedarwood, pipe tobacco, dark cocoa, sweet clove, low acidity, and heavy viscous mouthfeel.",
            waterUsage = "Low",
            riskLevel = "Medium (Beans are soft during hulling)"
        ),
        AtlasProcessingMethod(
            name = "Anaerobic & Carbonic Fermentation",
            alternativeNames = listOf("Anaerobic Maceration", "Carbonic Maceration (CM)"),
            description = "Borrowed from winemaking techniques. Whole or depulped cherries ferment in sealed, oxygen-free stainless steel or food-grade tanks, often pressurized with CO2.",
            keySteps = listOf(
                "Cherries sealed into airtight fermentation tanks",
                "Oxygen purged and CO2 injected or naturally generated",
                "Temperature, pH, and Brix sugar levels monitored over 48-120 hours",
                "Microbial lactic fermentations generate unique volatile aromatics",
                "Dried slowly on shaded raised drying beds"
            ),
            flavorProfile = "Wild tropical punch, cinnamon spice, bubblegum, passionfruit, and bright malic/lactic acidity.",
            waterUsage = "Low",
            riskLevel = "High (Requires strict temperature control)"
        )
    )

    val BREW_SCIENCE: List<AtlasBrewGuide> = listOf(
        AtlasBrewGuide(
            method = "Espresso Dial-in Science",
            brewRatio = "1:2 (e.g. 18g dose to 36g espresso yield)",
            grindSize = "Fine (200–300 microns, soft powdery grain)",
            waterTemp = "90°C – 94°C (194°F – 201°F)",
            brewTime = "25 – 30 seconds",
            keySteps = listOf(
                "Dose accurately to within 0.1g using digital scales",
                "Distribute bed evenly with WDT needle tool to eliminate channeling",
                "Tamp flat and level at 15–20kg pressure",
                "Flush group head briefly to stabilize brew temperature",
                "Start timer concurrently with pump activation",
                "Stop pump at target yield weight on scale (e.g. 36g)"
            ),
            proTips = "Flow too fast (<25s, sour/thin)? Grind finer. Flow too slow (>32s, bitter/astringent)? Grind coarser. Lock dose and yield while adjusting grind!"
        ),
        AtlasBrewGuide(
            method = "Filter & Pour-Over (V60 / Kalita)",
            brewRatio = "60g coffee per 1 Liter water (1:16.6 ratio; e.g. 15g to 250g water)",
            grindSize = "Medium (table salt or caster sugar texture)",
            waterTemp = "93°C – 96°C for light specialty roasts",
            brewTime = "2:45 – 3:30 minutes",
            keySteps = listOf(
                "Rinse paper filter with hot water to remove paper taste and preheat brewer",
                "Add grounds, tap to level, and create a shallow central divot",
                "Bloom: Pour 3x dry weight (45g) in water and swirl gently",
                "Wait 30-45 seconds to release trapped carbon dioxide",
                "Pour remainder in steady, gentle concentric spirals without washing outer walls",
                "Give gentle final swirl for a flat, uniform coffee bed upon drawdown"
            ),
            proTips = "Water chemistry matters: aim for total hardness around 50–120 ppm CaCO3 and buffer alkalinity of 40–50 ppm to avoid flat sourness or harsh bitterness."
        ),
        AtlasBrewGuide(
            method = "French Press / Immersion",
            brewRatio = "60g – 65g per 1 Liter water (e.g. 30g coffee to 500g boiling water)",
            grindSize = "Medium-Coarse",
            waterTemp = "96°C – 100°C (right off the boil)",
            brewTime = "4:00 min brew + 5:00 min settle (Hoffmann technique)",
            keySteps = listOf(
                "Add ground coffee to carafe and pour in full volume vigorously",
                "Wait 4 minutes without disturbing or plunging",
                "At 4:00, break the crust gently with a spoon; grounds sink to the bottom",
                "Skim off surface foam and floating chaff with two spoons",
                "Wait 5-8 minutes for fine particulates to settle quietly at the bottom",
                "Insert plunger just beneath surface to act as a pour strainer without plunging"
            ),
            proTips = "Never plunge to the bottom! Plunging violently agitates fine sediment back into suspension, making the cup muddy."
        ),
        AtlasBrewGuide(
            method = "Milk Steaming & Microfoam",
            brewRatio = "Fresh whole milk (3.5% fat, 3.2% protein)",
            grindSize = "N/A",
            waterTemp = "Finish at 60°C – 68°C (140°F – 155°F). Never exceed 70°C!",
            brewTime = "15 – 25 seconds",
            keySteps = listOf(
                "Purge steam wand with a clean damp cloth",
                "Position steam tip just beneath milk surface",
                "Turn steam on full: introduce air ('chirp') until milk reaches body temp (37°C)",
                "Submerge tip slightly and tilt pitcher to create a fast spinning vortex",
                "The vortex shears large bubbles into velvety, glossy microfoam",
                "Stop at 60-65°C: milk proteins are sweet and silky. Above 70°C, proteins denature"
            ),
            proTips = "Wipe steam wand immediately and purge steam again to prevent dried milk build-up."
        )
    )

    val ORIGINS: List<AtlasOriginCountry> = listOf(
        // AFRICA
        AtlasOriginCountry(
            country = "Ethiopia",
            continent = "Africa",
            harvestSeason = "October – January",
            typicalAltitude = "1,500 – 2,200m",
            commonVarieties = listOf("Heirloom", "Kurume", "Dega", "Wolisho", "74110", "74112"),
            commonProcesses = listOf("Washed", "Natural (Dry)", "Anaerobic"),
            flavorProfile = "Floral jasmine, bergamot, peach, apricot, citrus (lemon/lime), black tea (washed); ripe blueberry, strawberry, winey sweetness (natural).",
            overview = "The birthplace of coffee. Coffea arabica evolved in the wild mountain forests of southwestern Ethiopia. Grown mostly by smallholders in garden plots or semi-forest systems.",
            regions = listOf(
                AtlasRegion("Yirgacheffe", "1,750 – 2,200m", "October – January", "Intensely floral, jasmine, lemon zest, bergamot, delicate tea-like body"),
                AtlasRegion("Guji", "1,900 – 2,300m", "November – February", "Wild peach, ripe passionfruit, complex floral notes, rich honey sweetness"),
                AtlasRegion("Sidama / Bensa", "1,600 – 2,200m", "October – January", "Crisp citrus, stone fruit, cane sugar sweetness, bright balanced acidity"),
                AtlasRegion("Harrar", "1,500 – 2,100m", "November – February", "Historic dry-processed coffee: blueberry, dried fruit, dark chocolate, winey notes"),
                AtlasRegion("Jimma / Limu", "1,400 – 1,900m", "November – January", "Smooth balanced cup, cocoa, sweet spice, gentle citric acidity")
            )
        ),
        AtlasOriginCountry(
            country = "Kenya",
            continent = "Africa",
            harvestSeason = "Main crop: Oct – Dec; Fly crop: May – Jul",
            typicalAltitude = "1,500 – 2,100m",
            commonVarieties = listOf("SL-28", "SL-34", "Ruiru 11", "Batian", "K7"),
            commonProcesses = listOf("Washed (Double Fermentation)", "Natural"),
            flavorProfile = "Dynamic, complex, sparkling phosphoric acidity, blackcurrant, cassis, grapefruit, blackberry, tomato savory sweetness.",
            overview = "Renowned for producing some of the most dynamic, bright, and intensely flavorful coffees in the world, governed by cooperative washing stations and auction systems.",
            regions = listOf(
                AtlasRegion("Nyeri", "1,600 – 2,100m", "October – December", "Blackcurrant, red currant, sparkling grapefruit acidity, sweet berry finish"),
                AtlasRegion("Kirinyaga", "1,500 – 2,000m", "October – December", "Complex cassis, floral jasmine, lemon candy, juicy mouthfeel"),
                AtlasRegion("Kiambu", "1,500 – 1,900m", "October – December", "Rich chocolate, berry sweetness, deep citric acidity"),
                AtlasRegion("Embu", "1,400 – 1,900m", "October – December", "Plum, sweet citrus, balanced sweetness, clean finish")
            )
        ),
        AtlasOriginCountry(
            country = "Rwanda",
            continent = "Africa",
            harvestSeason = "March – July",
            typicalAltitude = "1,400 – 2,000m",
            commonVarieties = listOf("Red Bourbon", "Jackson"),
            commonProcesses = listOf("Fully Washed", "Natural", "Honey"),
            flavorProfile = "Floral, sparkling red currant, crisp red apple, sweet cane sugar, orange blossom, and black tea.",
            overview = "Known as 'The Land of a Thousand Hills'. Following 1994, Rwanda invested in specialty coffee washing stations, becoming an East African specialty benchmark.",
            regions = listOf(
                AtlasRegion("Huye", "1,600 – 2,100m", "March – July", "Red apple, honey sweetness, floral aromatics"),
                AtlasRegion("Nyamagabe", "1,700 – 2,100m", "March – July", "Crisp citric acidity, currant, sweet plum"),
                AtlasRegion("Lake Kivu", "1,500 – 1,900m", "March – July", "Orange blossom, black tea, smooth caramel sweetness")
            )
        ),
        AtlasOriginCountry(
            country = "Burundi",
            continent = "Africa",
            harvestSeason = "April – July",
            typicalAltitude = "1,400 – 2,000m",
            commonVarieties = listOf("Red Bourbon", "Jackson"),
            commonProcesses = listOf("Fully Washed", "Natural", "Honey"),
            flavorProfile = "Complex berry fruit, sweet fig, black tea, juicy mouthfeel, and bright malic apple acidity.",
            overview = "Burundi shares the same high-altitude volcanic hills and Bourbon varieties as Rwanda, with washing stations producing sweet, vibrant lots.",
            regions = listOf(
                AtlasRegion("Kayanza", "1,700 – 2,000m", "April – July", "Blackberry, sweet currant, complex spices, honey finish"),
                AtlasRegion("Ngozi", "1,600 – 1,850m", "April – July", "Clean citrus, black tea, bright acidity, caramel")
            )
        ),

        // AMERICAS
        AtlasOriginCountry(
            country = "Colombia",
            continent = "Americas",
            harvestSeason = "Main: Oct – Jan; Mitaca: Apr – Jun",
            typicalAltitude = "1,200 – 2,200m",
            commonVarieties = listOf("Castillo", "Caturra", "Colombia", "Pink Bourbon", "Geisha", "Chiroso", "Tabi"),
            commonProcesses = listOf("Washed", "Honey", "Natural", "Anaerobic"),
            flavorProfile = "Caramel, panela, sweet red apple, and milk chocolate; microlots feature passionfruit, strawberry, and floral honeysuckle.",
            overview = "The global benchmark for washed Arabica, cultivated across three steep Andean mountain cordilleras.",
            regions = listOf(
                AtlasRegion("Huila", "1,400 – 2,100m", "Main: Oct–Jan; Mitaca: Apr–Jun", "Sweet panela, crisp red apple, bright citrus, juicy body"),
                AtlasRegion("Nariño", "1,600 – 2,300m", "May – August", "Vibrant citric acidity, floral notes, high sweetness due to extreme altitude"),
                AtlasRegion("Cauca", "1,500 – 2,100m", "May – August", "Caramel, berries, crisp lime acidity, balanced finish"),
                AtlasRegion("Tolima", "1,400 – 2,000m", "Main: Mar–Jun; Mitaca: Oct–Dec", "Sweet stone fruit, red berry, panela, silky body"),
                AtlasRegion("Antioquia", "1,300 – 2,000m", "September – December", "Milk chocolate, hazelnut, soft citrus sweetness")
            )
        ),
        AtlasOriginCountry(
            country = "Brazil",
            continent = "Americas",
            harvestSeason = "May – September",
            typicalAltitude = "600 – 1,400m",
            commonVarieties = listOf("Mundo Novo", "Catuai", "Bourbon", "Catucai", "Aramosa"),
            commonProcesses = listOf("Natural (Dry)", "Pulped Natural (Cereja Descascada)", "Washed"),
            flavorProfile = "Low acidity, heavy creamy body, rich milk chocolate, hazelnut, roasted almond, caramel, and peanut butter notes.",
            overview = "The world's largest coffee producer, responsible for approximately one-third of the global crop. Pioneered pulped natural processing.",
            regions = listOf(
                AtlasRegion("Sul de Minas", "850 – 1,250m", "May – August", "Nutty chocolate, sweet caramel, round body, mild acidity"),
                AtlasRegion("Cerrado Mineiro", "800 – 1,300m", "May – August", "Chocolate and toffee sweetness, low acidity, heavy mouthfeel"),
                AtlasRegion("Mogiana", "900 – 1,200m", "May – August", "Sweet fruit, almond, caramel, silky smooth texture")
            )
        ),
        AtlasOriginCountry(
            country = "Costa Rica",
            continent = "Americas",
            harvestSeason = "December – March",
            typicalAltitude = "1,200 – 1,900m",
            commonVarieties = listOf("Caturra", "Catuai", "Villa Sarchi", "Geisha", "SL-28"),
            commonProcesses = listOf("Honey (White/Yellow/Red/Black)", "Washed", "Natural"),
            flavorProfile = "Clean, sweet brown sugar, stone fruit (apricot, peach), crisp green apple, and honeyed body.",
            overview = "Home of the Micro-Mill Revolution, where farmers established private processing mills to focus on quality honey lots.",
            regions = listOf(
                AtlasRegion("Tarrazú", "1,200 – 1,900m", "December – March", "Crisp malic acidity, brown sugar, orange blossom, sweet plum"),
                AtlasRegion("West Valley", "1,200 – 1,700m", "November – February", "Sweet toffee, peach, floral, exceptionally balanced"),
                AtlasRegion("Central Valley", "1,200 – 1,600m", "November – February", "Chocolate, honey, subtle stone fruit, soft citric acidity")
            )
        ),
        AtlasOriginCountry(
            country = "Guatemala",
            continent = "Americas",
            harvestSeason = "December – April",
            typicalAltitude = "1,300 – 2,000m",
            commonVarieties = listOf("Bourbon", "Caturra", "Catuai", "Typica", "Pache"),
            commonProcesses = listOf("Washed", "Natural"),
            flavorProfile = "Complex, chocolatey, toffee, crisp apple, red berries, and delicate floral notes with volcanic minerality.",
            overview = "Features diverse microclimates with fertile volcanic soils across mountain valleys.",
            regions = listOf(
                AtlasRegion("Antigua", "1,500 – 1,700m", "January – March", "Volcanic soil, rich chocolate, sweet caramel, elegant floral acidity"),
                AtlasRegion("Huehuetenango", "1,500 – 2,000m", "January – April", "Highest region, hot dry winds: vibrant fruit acidity, butterscotch, floral"),
                AtlasRegion("Lake Atitlán", "1,500 – 1,700m", "December – March", "Aromatic citrus, spicy cocoa, pleasant lingering finish")
            )
        ),
        AtlasOriginCountry(
            country = "Panama",
            continent = "Americas",
            harvestSeason = "December – March",
            typicalAltitude = "1,200 – 2,000m",
            commonVarieties = listOf("Geisha (Gesha)", "Typica", "Caturra", "Catuai", "Pacamara"),
            commonProcesses = listOf("Washed", "Natural", "Anaerobic"),
            flavorProfile = "Coveted Geishas: intense jasmine, bergamot, orange blossom, lemongrass, peach, and lychee.",
            overview = "Epicenter of luxury specialty coffee on the volcanic slopes of Volcán Barú in Chiriquí province.",
            regions = listOf(
                AtlasRegion("Boquete", "1,200 – 1,900m", "December – March", "Famous Geishas: jasmine, bergamot, peach, refined tea-like body"),
                AtlasRegion("Volcán", "1,300 – 2,000m", "December – March", "Cool volcanic slopes, vibrant acidity, complex floral notes")
            )
        ),

        // ASIA
        AtlasOriginCountry(
            country = "Indonesia",
            continent = "Asia",
            harvestSeason = "Sumatra: Oct – Mar; Java/Sulawesi: May – Sep",
            typicalAltitude = "900 – 1,800m",
            commonVarieties = listOf("S795", "Typica (Bergendal)", "Tim Tim", "Ateng"),
            commonProcesses = listOf("Giling Basah (Wet-Hulled)", "Washed", "Natural"),
            flavorProfile = "Earthy, cedarwood, dark baker's chocolate, tobacco, brown spice (clove/nutmeg), very low acidity, and heavy syrupy body.",
            overview = "One of the earliest producers outside Yemen, world-famous for Sumatra Giling Basah processing and volcanic terroirs.",
            regions = listOf(
                AtlasRegion("Sumatra (Aceh & Lake Toba)", "1,100 – 1,600m", "October – March", "Classic wet-hulled: dark cocoa, cedar, herbal spice, syrupy mouthfeel"),
                AtlasRegion("Java", "900 – 1,600m", "May – September", "Estates: cleaner washed profile, sweet spice, low acidity"),
                AtlasRegion("Sulawesi (Toraja)", "1,200 – 1,800m", "May – October", "Smooth, herbal spice, dark chocolate, sweet molasses")
            )
        ),
        AtlasOriginCountry(
            country = "Yemen",
            continent = "Asia",
            harvestSeason = "October – December",
            typicalAltitude = "1,500 – 2,400m",
            commonVarieties = listOf("Udaini", "Dawairi", "Tuffahi", "Jaadi", "Yemenia"),
            commonProcesses = listOf("Natural (Sun-Dried on Rooftops)"),
            flavorProfile = "Exotic, wild dried fruit, dark chocolate, cardamom, tobacco, cinnamon, and intense winey acidity.",
            overview = "Where the historical coffee trade began through the port of Al-Makha (Mocha), grown on ancient mountain stone terraces.",
            regions = listOf(
                AtlasRegion("Bani Mattar (Mattari)", "1,800 – 2,400m", "October – December", "Wild chocolate, dried fig, cardamom spice, winey acidity"),
                AtlasRegion("Haraaz", "1,700 – 2,300m", "October – December", "Sweet dried apricot, dark molasses, complex spice, deep body")
            )
        ),
        AtlasOriginCountry(
            country = "India",
            continent = "Asia",
            harvestSeason = "November – February",
            typicalAltitude = "900 – 1,600m",
            commonVarieties = listOf("S795", "Kent", "Cauvery", "SLN 9"),
            commonProcesses = listOf("Washed (Plantation)", "Natural (Cherry)", "Monsooned"),
            flavorProfile = "Low acidity, heavy creamy body, baker's chocolate, cardamom, pepper, nutmeg, sweet tobacco.",
            overview = "Historic origins in Chikmagalur, grown under shade canopy alongside spices (cardamom, pepper).",
            regions = listOf(
                AtlasRegion("Chikmagalur / Baba Budan", "1,000 – 1,600m", "November – February", "Cocoa, sweet spice, nutty, full body"),
                AtlasRegion("Coorg (Kodagu)", "900 – 1,400m", "November – February", "Shade-grown, pepper and cardamom notes, chocolate, low acidity")
            )
        )
    )
}
