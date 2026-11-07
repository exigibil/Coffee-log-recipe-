package com.example.data.atlas

/**
 * Curated repository of specialty coffee knowledge from James Hoffmann's The World Atlas of Coffee (2nd Edition).
 */
object WorldAtlasOfCoffeeRepository {

    val VARIETIES: List<AtlasVariety> = listOf(
        AtlasVariety(
            name = "Typica",
            species = "Coffea arabica",
            origin = "Yemen / Ethiopia (spread globally by the Dutch from Java & Amsterdam)",
            lineage = "Original Arabica selection from which most historical cultivars descended",
            description = "The historic base of global Arabica production. Spread by the Dutch in the early 18th century. Plants have conical trees with lateral branches forming a 50-70 degree angle with the vertical stem. Susceptible to all major coffee diseases.",
            cupProfile = "Exceptional sweetness, clean cup, delicate floral notes and bright, refined acidity. Often considered the benchmark for pure Arabica cup quality.",
            leafRustResistance = "Low (Highly susceptible)",
            yield = "Low",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "Bourbon",
            species = "Coffea arabica",
            origin = "Île Bourbon (now La Réunion), off the east coast of Madagascar",
            lineage = "Natural mutation of Typica introduced by French missionaries around 1708",
            description = "A renowned mutation that produces 20-30% more fruit than Typica. Broad leaves with crinkly edges and dense fruit clusters. Requires careful agronomy but yields sweet, complex lots.",
            cupProfile = "Prized for distinctive sweetness, complex sugary notes (caramel, panela), round body, and balanced malic/citric acidity.",
            leafRustResistance = "Low (Susceptible to leaf rust, berry disease and nematodes)",
            yield = "Medium (higher than Typica)",
            cherryColor = "Red, Yellow, or Pink/Orange"
        ),
        AtlasVariety(
            name = "Geisha (Gesha)",
            species = "Coffea arabica",
            origin = "Gesha region of southwestern Ethiopia (collected in 1931, brought to Costa Rica via CATIE, then Panama)",
            lineage = "Wild Ethiopian landrace accessions",
            description = "Shot to global superstardom at the 2004 Best of Panama competition with Hacienda La Esmeralda. Features slender elongated trees, pointed leaves, and distinctive elongated seeds.",
            cupProfile = "World-famous for intoxicating jasmine, bergamot, orange blossom, lemongrass, peach, and tea-like floral and stone-fruit complexities.",
            leafRustResistance = "Moderate tolerance to some races of leaf rust, low to others",
            yield = "Low",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "Caturra",
            species = "Coffea arabica",
            origin = "Serra do Caparaó, Brazil (discovered in 1937)",
            lineage = "Single-gene dwarf mutation of Bourbon",
            description = "Dwarf statured variety allowing dense planting and easy manual harvesting. Highly popular throughout Colombia, Costa Rica, and Central America. Prone to overbearing if unmanaged.",
            cupProfile = "Bright, crisp citric acidity, medium body, sweet cane sugar and citrus blossom notes when grown above 1,200m.",
            leafRustResistance = "Low (Susceptible)",
            yield = "High (under proper fertilization)",
            cherryColor = "Red or Yellow"
        ),
        AtlasVariety(
            name = "Catuai",
            species = "Coffea arabica",
            origin = "Campinas, Brazil (bred by Instituto Agronômico de Campinas, released 1972)",
            lineage = "Artificial hybrid of Mundo Novo (Typica x Bourbon) and Caturra",
            description = "Bred for high productivity and compact size to withstand high winds and rain. Cherries hold tenaciously to branches, preventing premature cherry drop during stormy harvest seasons.",
            cupProfile = "Clean, approachable, roasted nuts, cocoa, caramel sweetness, mild citric acidity.",
            leafRustResistance = "Low (Susceptible to rust and nematodes)",
            yield = "Very High",
            cherryColor = "Red or Yellow"
        ),
        AtlasVariety(
            name = "Mundo Novo",
            species = "Coffea arabica",
            origin = "Mundo Novo (now Urupês), São Paulo, Brazil (1943)",
            lineage = "Natural cross between Typica (Sumatra) and Red Bourbon",
            description = "Vigorous, tall tree resistant to strong winds. Heavily planted across Brazil and parts of South America.",
            cupProfile = "Sweet, chocolatey, heavy body, low to moderate acidity; classic Brazilian profile.",
            leafRustResistance = "Low",
            yield = "High",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "Maragogype",
            species = "Coffea arabica",
            origin = "Maragogipe, Bahia, Brazil (1870)",
            lineage = "Spontaneous dominant mutation of Typica",
            description = "Famous 'elephant bean' with enormous leaves, giant flowers, and massive seeds. Requires considerable room between trees.",
            cupProfile = "Heavy body, mellow acidity, woodsy spice, dried fruit, cocoa.",
            leafRustResistance = "Low",
            yield = "Very Low",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "Pacamara",
            species = "Coffea arabica",
            origin = "El Salvador (ISIC breeding program, 1958)",
            lineage = "Cross between Pacas (Bourbon mutation) and Maragogype",
            description = "Developed over 30 years of pedigree selection. Retains the huge beans of Maragogype with the compact stature and yield of Pacas.",
            cupProfile = "Incredible range: tropical fruits, berries, floral jasmine, dark chocolate, savory umami, and occasionally herbal/rosemary nuances.",
            leafRustResistance = "Low",
            yield = "Medium to High",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "SL-28",
            species = "Coffea arabica",
            origin = "Kenya (selected by Scott Agricultural Laboratories in 1935)",
            lineage = "Selected from a single drought-resistant tree labeled 'Tanganyika DR' in northern Tanzania",
            description = "The hallmark variety of Kenyan specialty coffee. Broad bronze-tipped leaves. Thrives at medium-to-high elevations without irrigation.",
            cupProfile = "Explosive blackcurrant, cassis, grapefruit, blackberry, sparkling phosphoric acidity, and winey complexity.",
            leafRustResistance = "Low (Highly susceptible to leaf rust & CBD)",
            yield = "Medium",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "SL-34",
            species = "Coffea arabica",
            origin = "Kenya (selected by Scott Agricultural Laboratories)",
            lineage = "French Mission Bourbon selection from Loresho Estate in Kabete, Kenya",
            description = "Tall tree with dark bronze-tipped young leaves, adapted to high rainfall and high altitudes in the Kenyan central highlands.",
            cupProfile = "Deep berry sweetness, black cherry, dark plum, heavy body, and sparkling citric acidity.",
            leafRustResistance = "Low",
            yield = "High at high altitudes",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "Pacas",
            species = "Coffea arabica",
            origin = "Santa Ana, El Salvador (discovered in 1949 by the Pacas family)",
            lineage = "Natural dwarf mutation of Bourbon (similar to Caturra)",
            description = "Compact stature, high branching density, tolerant to wind and drought. Makes up around 25% of El Salvador's total coffee production.",
            cupProfile = "Sweet, chocolatey, soft citric acidity, notes of stone fruit and brown sugar.",
            leafRustResistance = "Low",
            yield = "Medium to High",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "Villa Sarchi",
            species = "Coffea arabica",
            origin = "Sarchí, Alajuela, Costa Rica (1950s)",
            lineage = "Natural dwarf mutation of Bourbon",
            description = "Compact tree with branches angled at 45 degrees, adapted to high altitudes, cool temperatures, and windy mountain valleys.",
            cupProfile = "Intense fruit acidity, sweet red apple, berries, and refined floral undertones.",
            leafRustResistance = "Low",
            yield = "Medium",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "Castillo",
            species = "Coffea arabica",
            origin = "Chinchiná, Caldas, Colombia (Cenicafé, released 2005)",
            lineage = "Pedigree selection from Caturra x Timor Hybrid (Híbrido de Timor)",
            description = "Developed by Cenicafé to replace Colombia variety with high resistance to Coffee Leaf Rust (Roya). Now the predominant variety across Colombia.",
            cupProfile = "Clean, sweet citrus, red apple, caramel, panela, with juicy body and vibrant acidity when grown at high elevations.",
            leafRustResistance = "High (Resistant to Coffee Leaf Rust and CBD)",
            yield = "Very High",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "S795",
            species = "Coffea arabica",
            origin = "Balehonnur, Karnataka, India (CCRI, released 1940s)",
            lineage = "Cross between Kent (Typica selection) and Coffea canephora (Robusta)",
            description = "One of the earliest rust-resistant cultivars in Asia, widely grown across India and Indonesia (Sumatra, Java, Bali).",
            cupProfile = "Syrupy body, dark chocolate, brown spices, mocha, nutmeg, and low acidity.",
            leafRustResistance = "Moderate (resistant to older rust strains)",
            yield = "High",
            cherryColor = "Red"
        ),
        AtlasVariety(
            name = "Coffea eugenioides",
            species = "Coffea eugenioides",
            origin = "Highlands of East Africa (Great Lakes region)",
            lineage = "One of the two diploid parent species that hybridized with C. canephora to form Arabica",
            description = "A rare diploid wild species with very low caffeine content (roughly 0.2%). Cherries are small and seeds are tiny.",
            cupProfile = "Shockingly sweet with virtually zero bitterness, notes of toasted marshmallow, papaya, cereal milk, and candied citrus.",
            leafRustResistance = "Variable",
            yield = "Very Low",
            cherryColor = "Red"
        )
    )

    val PROCESSING_METHODS: List<AtlasProcessingMethod> = listOf(
        AtlasProcessingMethod(
            name = "Natural (Dry) Process",
            alternativeNames = listOf("Dry Process", "Sun-Dried"),
            description = "The oldest, most traditional processing method in coffee history. Ripe cherries are harvested and immediately spread out in thin layers on brick patios or raised African drying beds without removing skin or pulp.",
            keySteps = listOf(
                "Cherries harvested at peak ripeness",
                "Spread onto raised beds or clean patios (1-2 layers deep)",
                "Turned every 30-60 minutes to prevent mold, over-fermentation, and rotting",
                "Dried for 2 to 4 weeks until moisture content drops to 10-12%",
                "Mechanically hulled to remove the dried fruit husk and parchment in one step"
            ),
            flavorProfile = "Big fruity sweetness, blueberry, strawberry, dried apricot, winey booziness, and heavy, creamy body with lower perceived acidity.",
            waterUsage = "Near Zero (Most ecological water footprint)",
            riskLevel = "High (Requires constant turning and meticulous monitoring to avoid mold or defect)"
        ),
        AtlasProcessingMethod(
            name = "Washed (Wet) Process",
            alternativeNames = listOf("Wet Process", "Fully Washed"),
            description = "Developed to produce cleaner, more consistent coffee lots with lower drying risk. The skin and fruit flesh (mucilage) are stripped off the seeds using depulpers and microbial fermentation tanks before drying.",
            keySteps = listOf(
                "Cherries floated in water tanks to remove 'floaters' (under-ripes/defects)",
                "Cherries passed through a mechanical depulper to strip outer skin",
                "Seeds placed in fermentation tanks for 12 to 36 hours where natural enzymes break down mucilage",
                "Thoroughly washed in clean water washing channels to remove all degraded pectin",
                "Dried on patios or drying beds to 10-12% moisture",
                "Rested in parchment before dry milling"
            ),
            flavorProfile = "Clarity of origin, vibrant and sparkling acidity, distinct floral and crisp citrus notes, light-to-medium clean tea-like body.",
            waterUsage = "High (Modern eco-pulpers reduce water dramatically)",
            riskLevel = "Low to Medium (Consistent, predictable outcomes)"
        ),
        AtlasProcessingMethod(
            name = "Honey (Miel) / Pulped Natural",
            alternativeNames = listOf("Pulped Natural", "Semi-Washed", "Miel", "Yellow/Red/Black Honey"),
            description = "Pioneered in Brazil ('Cereja Descascada') and perfected in Costa Rica and El Salvador. The outer skin is depulped, but varying percentages of the sticky mucilage (honey) are intentionally left on the parchment during sun-drying.",
            keySteps = listOf(
                "Cherries depulped with eco-pulpers set to calibrate retained mucilage",
                "White/Yellow Honey: 10-25% mucilage left; dried in direct sunlight (fast drying, 8 days)",
                "Red Honey: 50% mucilage left; dried on raised beds with partial shade (12-15 days)",
                "Black Honey: 100% mucilage left; turned less often under heavy shade cloth (2-3 weeks)",
                "Dried slowly until parchment turns golden yellow to deep mahogany black"
            ),
            flavorProfile = "Rich honey sweetness, stone fruit (peach, plum), mild acidity, and round, velvety mouthfeel bridging washed clarity and natural body.",
            waterUsage = "Low (Eco-pulpers use minimal water)",
            riskLevel = "Medium (Requires careful airflow and frequent raking to avoid sticking)"
        ),
        AtlasProcessingMethod(
            name = "Giling Basah (Wet-Hulled)",
            alternativeNames = listOf("Wet-Hulled", "Sumatran Process"),
            description = "A unique indigenous method almost exclusively practiced in Indonesia (Sumatra, Sulawesi, Flores) due to high humidity and frequent tropical rains where traditional drying is impossible.",
            keySteps = listOf(
                "Farmers depulp cherries using hand-cranked wooden depulpers",
                "Fermented overnight in woven plastic bags to loosen mucilage",
                "Washed by hand and dried for just 1-2 days until moisture is 30-50%",
                "Sold in wet parchment to collectors and taken to dry mills",
                "Mechanically hulled while still wet and soft (crushing bean structure and turning seeds blue-green)",
                "Naked green beans dried on patios to final 11-12% moisture"
            ),
            flavorProfile = "Earthy, cedarwood, fresh tobacco, dark chocolate, baker's cocoa, herbal, spicy (nutmeg, clove), low acidity, and immense syrupy body.",
            waterUsage = "Low",
            riskLevel = "Medium (Beans are vulnerable to crushing and physical damage during wet hulling)"
        ),
        AtlasProcessingMethod(
            name = "Anaerobic & Carbonic Maceration",
            alternativeNames = listOf("Anaerobic Fermentation", "Carbonic Maceration (CM)"),
            description = "Borrowed from winemaking and embraced by modern specialty innovators. Whole cherries or depulped coffee ferment inside airtight stainless steel tanks or sealed plastic drums devoid of oxygen, often pressurized with CO2.",
            keySteps = listOf(
                "Cherries sealed in oxygen-depleted sealed fermentation vessels",
                "CO2 is pumped in (Carbonic Maceration) or naturally produced by yeast metabolism (Anaerobic)",
                "Temperature, pH, and Brix sugar levels monitored over 48-120+ hours",
                "Lactic and alcoholic fermentations yield unique aromatic esters and volatile organic acids",
                "Slowly dried on shaded African raised beds"
            ),
            flavorProfile = "Wildly aromatic: bubblegum, cinnamon, tropical punch, passionfruit, lavender, ripe banana, and intense complex tartaric/lactic acidity.",
            waterUsage = "Low",
            riskLevel = "High (Requires precise temperature control to prevent acetic vinegar spoilage)"
        )
    )

    val BREW_SCIENCE: List<AtlasBrewGuide> = listOf(
        AtlasBrewGuide(
            method = "Espresso Dial-in Science",
            brewRatio = "1:2 (e.g. 18g dry grounds to 36g liquid espresso)",
            grindSize = "Very Fine (powder with fine grain texture, 200–300 microns)",
            waterTemp = "90°C – 94°C (194°F – 201°F)",
            brewTime = "25 – 30 seconds",
            keySteps = listOf(
                "Dose precisely to within 0.1g using digital scales (lock dry dose)",
                "Distribute evenly with WDT needle tool to eliminate clumps and micro-channels",
                "Tamp perfectly level with straight wrist at 15–20kg pressure",
                "Flush group head for 2-3 seconds to stabilize water temperature",
                "Start timer simultaneously with pump activation",
                "Weigh liquid yield on scale and stop pump at target weight (e.g. 36.0g)"
            ),
            proTips = "If shot runs faster than 25s (sour/thin): grind finer. If shot runs over 32s (bitter/dry/astringent): grind coarser. Maintain brew ratio while adjusting grind size!"
        ),
        AtlasBrewGuide(
            method = "Filter & Pour-Over (V60, Chemex, Kalita)",
            brewRatio = "60g coffee per 1 Liter water (1:16.6 ratio; e.g. 15g coffee to 250g water)",
            grindSize = "Medium (like kosher sea salt or caster sugar)",
            waterTemp = "93°C – 96°C (200°F – 205°F) for light specialty roasts",
            brewTime = "2:45 – 3:30 minutes",
            keySteps = listOf(
                "Rinse paper filter with boiling water to eliminate paper taste and pre-heat brewer",
                "Add ground coffee and level bed; create slight divot in center",
                "The Bloom: Pour 3x dry weight in water (45g for 15g dose) and swirl gently",
                "Wait 30-45 seconds to let trapped CO2 degas (dough-like expansion)",
                "Pour remaining water in steady, gentle concentric spirals without washing down outer walls",
                "Give final gentle swirl to ensure a flat, even coffee bed at drawdown"
            ),
            proTips = "Water composition is critical! Aim for total hardness around 50–120 ppm CaCO3 and buffer alkalinity of 40–50 ppm to avoid flat sourness or harsh bitterness."
        ),
        AtlasBrewGuide(
            method = "French Press / Immersion",
            brewRatio = "60g – 65g per 1 Liter water (e.g. 30g coffee to 500g boiling water)",
            grindSize = "Medium-Coarse to Medium",
            waterTemp = "96°C – 100°C (immediately off the boil)",
            brewTime = "4:00 minutes brew + 5:00 minutes settle (Hoffmann technique)",
            keySteps = listOf(
                "Add grounds to carafe and pour in full water volume vigorously to wet all grounds",
                "Wait 4 minutes without plunging",
                "At 4:00, stir top crust gently with a spoon; grounds will sink to the bottom",
                "Scoop off remaining foam and floating chaff with two spoons",
                "Wait another 5-8 minutes for fine particulates to settle undisturbed at base",
                "Insert plunger just beneath surface to act as a strainer without pressing to the bottom"
            ),
            proTips = "Never plunge all the way down! Pressing violently agitates fine grounds back into suspension, muddying the cup."
        ),
        AtlasBrewGuide(
            method = "Milk Steaming & Microfoam Science",
            brewRatio = "Whole milk (3.5% fat, 3.2% protein)",
            grindSize = "N/A",
            waterTemp = "Final temperature: 60°C – 68°C (140°F – 155°F). Never exceed 70°C!",
            brewTime = "15 – 25 seconds",
            keySteps = listOf(
                "Purge steam wand with cloth to clear condensed water",
                "Submerge steam tip just below surface of cold fresh milk",
                "Turn steam on full blast: introduce air ('chirp' sound) until milk reaches body temperature (37°C)",
                "Bury tip slightly deeper and tilt pitcher to create a vigorous vortex (spinning whirlpool)",
                "The vortex shears large bubbles into glossy, silky microfoam with no visible bubbles",
                "Stop at 60-65°C: milk proteins are sweet and velvety. Over 70°C, proteins denature and milk scalds"
            ),
            proTips = "Wipe steam wand immediately and purge steam again to keep milk from baking onto wand internals."
        )
    )

    val ORIGINS: List<AtlasOriginCountry> = listOf(
        // AFRICA
        AtlasOriginCountry(
            country = "Ethiopia",
            continent = "Africa",
            harvestSeason = "October – January",
            typicalAltitude = "1,500 – 2,200m (4,900 – 7,200ft)",
            commonVarieties = listOf("Heirloom", "Kurume", "Dega", "Wolisho", "74110", "74112"),
            commonProcesses = listOf("Washed", "Natural (Dry)", "Anaerobic"),
            flavorProfile = "Incredible range: floral jasmine, bergamot, peach, apricot, citrus (lemon/lime), black tea (washed); ripe blueberry, strawberry, winey sweetness (natural).",
            overview = "The birthplace of coffee. Coffea arabica evolved in the wild forests of southwestern Ethiopia. Almost all coffee is grown by smallholders in garden plots or semi-forest systems. Known for unmatched genetic diversity and iconic regions like Yirgacheffe, Sidama, and Guji.",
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
            harvestSeason = "Main crop: October – December; Fly crop: May – July",
            typicalAltitude = "1,500 – 2,100m (4,900 – 6,900ft)",
            commonVarieties = listOf("SL-28", "SL-34", "Ruiru 11", "Batian", "K7"),
            commonProcesses = listOf("Washed (Double Fermentation / Kenyan 72h Wash)", "Natural"),
            flavorProfile = "Dynamic, complex, sparkling phosphoric acidity, blackcurrant, cassis, grapefruit, blackberry, tomato savory sweetness.",
            overview = "Renowned for producing some of the most dynamic, bright, and intensely flavorful coffees in the world. Governed by a cooperative factory system and the Nairobi Coffee Exchange auction. Famous for rigorous double-fermentation soaking.",
            regions = listOf(
                AtlasRegion("Nyeri", "1,600 – 2,100m", "October – December", "Blackcurrant, red currant, sparkling grapefruit acidity, sweet berry finish"),
                AtlasRegion("Kirinyaga", "1,500 – 2,000m", "October – December", "Complex cassis, floral jasmine, lemon candy, juicy mouthfeel"),
                AtlasRegion("Kiambu", "1,500 – 1,900m", "October – December", "Rich chocolate, berry sweetness, deep citric acidity"),
                AtlasRegion("Embu", "1,400 – 1,900m", "October – December", "Plum, sweet citrus, balanced sweetness, clean finish"),
                AtlasRegion("Machakos", "1,400 – 1,800m", "October – December", "Sweet citrus, mild body, pleasant floral hints")
            )
        ),
        AtlasOriginCountry(
            country = "Rwanda",
            continent = "Africa",
            harvestSeason = "March – July",
            typicalAltitude = "1,400 – 2,000m (4,600 – 6,600ft)",
            commonVarieties = listOf("Red Bourbon", "Jackson", "BM 139"),
            commonProcesses = listOf("Fully Washed", "Natural", "Honey"),
            flavorProfile = "Floral, sparkling red currant, crisp red apple, sweet cane sugar, orange blossom, and black tea.",
            overview = "Known as 'The Land of a Thousand Hills'. Following the devastating 1994 genocide, Rwanda rebuilt its economy through investment in specialty coffee washing stations, becoming a crown jewel of East African specialty coffee.",
            regions = listOf(
                AtlasRegion("Huye", "1,600 – 2,100m", "March – July", "Red apple, honey sweetness, floral aromatics"),
                AtlasRegion("Nyamagabe", "1,700 – 2,100m", "March – July", "Crisp citric acidity, currant, sweet plum"),
                AtlasRegion("Lake Kivu / Rutsiro", "1,500 – 1,900m", "March – July", "Orange blossom, black tea, smooth caramel sweetness")
            )
        ),
        AtlasOriginCountry(
            country = "Burundi",
            continent = "Africa",
            harvestSeason = "April – July",
            typicalAltitude = "1,400 – 2,000m (4,600 – 6,600ft)",
            commonVarieties = listOf("Red Bourbon", "Jackson"),
            commonProcesses = listOf("Fully Washed", "Natural", "Honey"),
            flavorProfile = "Complex berry fruit, sweet fig, black tea, juicy mouthfeel, and bright malic apple acidity.",
            overview = "Burundi shares the same high-altitude volcanic hills and Bourbon varieties as Rwanda. Smallholders deliver cherries to communal wet mills (SOGESTALs or private washing stations).",
            regions = listOf(
                AtlasRegion("Kayanza", "1,700 – 2,000m", "April – July", "Blackberry, sweet currant, complex spices, honey finish"),
                AtlasRegion("Ngozi", "1,600 – 1,850m", "April – July", "Clean citrus, black tea, bright acidity, caramel"),
                AtlasRegion("Muyinga", "1,500 – 1,800m", "April – July", "Stone fruit, pleasant sweetness, juicy body")
            )
        ),

        // AMERICAS
        AtlasOriginCountry(
            country = "Colombia",
            continent = "Americas",
            harvestSeason = "Main crop: October – January; Mitaca (fly crop): April – June",
            typicalAltitude = "1,200 – 2,200m (3,900 – 7,200ft)",
            commonVarieties = listOf("Castillo", "Caturra", "Colombia", "Pink Bourbon", "Geisha", "Chiroso", "Tabi", "Typica"),
            commonProcesses = listOf("Washed", "Honey", "Natural", "Anaerobic Fermentations"),
            flavorProfile = "Classic Colombian: caramel, panela, sweet red apple, and milk chocolate; modern microlots boast exotic passionfruit, strawberry, and floral honeysuckle.",
            overview = "The world's third largest coffee producer and the benchmark for washed Arabica. Cultivated on steep Andean mountain slopes across three mountain cordilleras. Supported by the National Federation of Coffee Growers (FNC) and Cenicafé.",
            regions = listOf(
                AtlasRegion("Huila", "1,400 – 2,100m", "Main: Oct–Jan; Mitaca: Apr–Jun", "Sweet panela, crisp red apple, bright citrus, juicy body"),
                AtlasRegion("Nariño", "1,600 – 2,300m", "May – August", "Vibrant citric acidity, floral notes, high sweetness due to high altitude"),
                AtlasRegion("Cauca", "1,500 – 2,100m", "May – August", "Caramel, berries, crisp lime acidity, balanced finish"),
                AtlasRegion("Tolima", "1,400 – 2,000m", "Main: Mar–Jun; Mitaca: Oct–Dec", "Sweet stone fruit, red berry, panela, silky body"),
                AtlasRegion("Antioquia", "1,300 – 2,000m", "September – December", "Classic Colombian: milk chocolate, hazelnut, soft citrus sweetness")
            )
        ),
        AtlasOriginCountry(
            country = "Brazil",
            continent = "Americas",
            harvestSeason = "May – September",
            typicalAltitude = "600 – 1,400m (2,000 – 4,600ft)",
            commonVarieties = listOf("Mundo Novo", "Catuai", "Bourbon (Yellow & Red)", "Catucai", "Icatu", "Topazio", "Aramosa"),
            commonProcesses = listOf("Natural (Dry)", "Pulped Natural (Cereja Descascada)", "Washed"),
            flavorProfile = "Low acidity, heavy creamy body, rich milk chocolate, hazelnut, roasted almond, caramel, and peanut butter notes.",
            overview = "The undisputed giant of global coffee, producing approximately one-third of the world's coffee. Pioneered mechanical harvesting on vast flat fazendas and developed the pulped natural processing technique.",
            regions = listOf(
                AtlasRegion("Sul de Minas", "850 – 1,250m", "May – August", "Nutty chocolate, sweet caramel, round body, mild acidity"),
                AtlasRegion("Cerrado Mineiro", "800 – 1,300m", "May – August", "Well-defined chocolate and toffee sweetness, low acidity, heavy mouthfeel"),
                AtlasRegion("Mogiana / Alta Mogiana", "900 – 1,200m", "May – August", "Sweet fruit, almond, caramel, silky smooth texture"),
                AtlasRegion("Espírito Santo", "700 – 1,200m", "May – September", "High quality washed Arabicas and specialty Conilon (Robusta)"),
                AtlasRegion("Bahia (Chapada Diamantina)", "1,000 – 1,400m", "June – October", "Uniquely sweet and fruity, pleasant acidity, cocoa finish")
            )
        ),
        AtlasOriginCountry(
            country = "Costa Rica",
            continent = "Americas",
            harvestSeason = "December – March",
            typicalAltitude = "1,200 – 1,900m (3,900 – 6,200ft)",
            commonVarieties = listOf("Caturra", "Catuai", "Villa Sarchi", "Geisha", "SL-28", "Centroamericano"),
            commonProcesses = listOf("Honey (White, Yellow, Red, Black)", "Washed", "Natural"),
            flavorProfile = "Clean, sweet brown sugar, stone fruit (apricot, peach), crisp green apple, and honeyed body.",
            overview = "Home to the Micro-Mill Revolution of the early 2000s, where progressive farmers bought their own micro-processing equipment instead of selling to large commercial mills. Arabica cultivation is legally mandated by law.",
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
            typicalAltitude = "1,300 – 2,000m (4,300 – 6,600ft)",
            commonVarieties = listOf("Bourbon", "Caturra", "Catuai", "Typica", "Maragogype", "Pache"),
            commonProcesses = listOf("Washed", "Natural"),
            flavorProfile = "Complex, chocolatey, toffee, crisp apple, red berries, and delicate floral notes with distinct volcanic minerality.",
            overview = "Blessed with exceptional microclimates, mineral-rich volcanic soils, and consistent rainfall. Promoted globally by Anacafé (the National Coffee Association).",
            regions = listOf(
                AtlasRegion("Antigua", "1,500 – 1,700m", "January – March", "Volcanic soil, rich chocolate, sweet caramel, elegant floral acidity"),
                AtlasRegion("Huehuetenango", "1,500 – 2,000m", "January – April", "Highest region, hot dry winds: vibrant fruit acidity, butterscotch, floral"),
                AtlasRegion("Cobán", "1,300 – 1,500m", "December – March", "Cloud-forest microclimate ('Chipi-chipi' rain): sweet fruit, cocoa, round body"),
                AtlasRegion("Lake Atitlán", "1,500 – 1,700m", "December – March", "Aromatic citrus, spicy cocoa, pleasant lingering finish")
            )
        ),
        AtlasOriginCountry(
            country = "Panama",
            continent = "Americas",
            harvestSeason = "December – March",
            typicalAltitude = "1,200 – 2,000m (3,900 – 6,600ft)",
            commonVarieties = listOf("Geisha (Gesha)", "Typica", "Caturra", "Catuai", "Pacamara"),
            commonProcesses = listOf("Washed", "Natural", "Anaerobic", "Slow Dry"),
            flavorProfile = "World's most coveted Geishas: intense jasmine, bergamot, orange blossom, lemongrass, peach, and lychee.",
            overview = "The epicenter of luxury specialty coffee. Farms nestled around the slopes of Volcán Barú in Chiriquí province benefit from cool misty rains ('bajareque') and rich volcanic soil.",
            regions = listOf(
                AtlasRegion("Boquete", "1,200 – 1,900m", "December – March", "Famous Geishas: jasmine, bergamot, peach, refined tea-like body"),
                AtlasRegion("Volcán", "1,300 – 2,000m", "December – March", "Cool volcanic slopes, vibrant acidity, complex floral notes"),
                AtlasRegion("Renacimiento", "1,100 – 1,500m", "December – March", "Sweet chocolate, stone fruit, clean balanced cup")
            )
        ),

        // ASIA
        AtlasOriginCountry(
            country = "Indonesia",
            continent = "Asia",
            harvestSeason = "Sumatra: October – March; Java/Sulawesi: May – September",
            typicalAltitude = "900 – 1,800m (3,000 – 5,900ft)",
            commonVarieties = listOf("S795", "Typica (Bergendal)", "Tim Tim", "Ateng", "Catimor", "Andungsari"),
            commonProcesses = listOf("Giling Basah (Wet-Hulled)", "Washed", "Natural"),
            flavorProfile = "Earthy, cedarwood, dark baker's chocolate, tobacco, brown spice (clove/nutmeg), very low acidity, and heavy syrupy body.",
            overview = "The Dutch East India Company planted coffee in Java in 1699, making Indonesia one of the earliest commercial producers outside Yemen. Today, world-famous for Sumatra Giling Basah processing and distinct volcanic terroirs.",
            regions = listOf(
                AtlasRegion("Sumatra (Aceh & Lake Toba)", "1,100 – 1,600m", "October – March", "Classic wet-hulled: dark cocoa, cedar, herbal spice, syrupy mouthfeel"),
                AtlasRegion("Java", "900 – 1,600m", "May – September", "Government estates (Ijen): cleaner washed profile, sweet spice, low acidity"),
                AtlasRegion("Sulawesi (Toraja)", "1,200 – 1,800m", "May – October", "Smooth, herbal spice, dark chocolate, sweet molasses"),
                AtlasRegion("Bali (Kintamani)", "1,200 – 1,600m", "May – October", "Volcanic slopes, sweet citrus, orange peel, clean body")
            )
        ),
        AtlasOriginCountry(
            country = "Yemen",
            continent = "Asia",
            harvestSeason = "October – December",
            typicalAltitude = "1,500 – 2,400m (4,900 – 7,900ft)",
            commonVarieties = listOf("Udaini", "Dawairi", "Tuffahi", "Jaadi", "Yemenia"),
            commonProcesses = listOf("Natural (Sun-Dried on Rooftops)"),
            flavorProfile = "Exotic, wild dried fruit, dark chocolate, cardamom, tobacco, cinnamon, and intense winey acidity.",
            overview = "Where the commercial coffee trade began through the port of Al-Makha (Mocha). Trees have grown on arid stone mountain terraces for over five centuries, relying on rare heirloom cultivars that are genetically distinct from standard Arabicas.",
            regions = listOf(
                AtlasRegion("Bani Mattar (Mattari)", "1,800 – 2,400m", "October – December", "Wild chocolate, dried fig, cardamom spice, winey acidity"),
                AtlasRegion("Haraaz", "1,700 – 2,300m", "October – December", "Sweet dried apricot, dark molasses, complex spice, deep body")
            )
        ),
        AtlasOriginCountry(
            country = "India",
            continent = "Asia",
            harvestSeason = "November – February",
            typicalAltitude = "900 – 1,600m (3,000 – 5,200ft)",
            commonVarieties = listOf("S795", "Kent", "Cauvery (Catimor)", "SLN 9", "Robusta CXR"),
            commonProcesses = listOf("Washed (Plantation)", "Natural (Cherry)", "Monsooned"),
            flavorProfile = "Low acidity, heavy creamy body, baker's chocolate, cardamom, pepper, nutmeg, sweet tobacco.",
            overview = "According to legend, Baba Budan smuggled seven fertile seeds from Yemen to the hills of Chikmagalur in the 17th century. Famous for shade-grown agroforestry intercropped with pepper, cardamom, and cinnamon, as well as Monsooned Malabar.",
            regions = listOf(
                AtlasRegion("Chikmagalur / Baba Budan", "1,000 – 1,600m", "November – February", "Historic birthplace: cocoa, sweet spice, nutty, full body"),
                AtlasRegion("Coorg (Kodagu)", "900 – 1,400m", "November – February", "Shade-grown, pepper and cardamom notes, chocolate, low acidity"),
                AtlasRegion("Malabar Coast", "Sea level (monsooning)", "June – September", "Monsooned Malabar: low acidity, musty, woodsy, thick crema for espresso")
            )
        )
    )
}
