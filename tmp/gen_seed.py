import re
import os

with open('public/assets/aistudio/coffee-log_6ebe11a3.jsx', 'r') as f:
    content = f.read()

roaster_colors = {
  'Dropshoot': ('#2E3D5A', '#E0E8F4', '#3C5C8B'),
  'Guido': ('#3D4A3D', '#E8E4D8', '#5C6B52'),
  'Mabo': ('#5A3A2E', '#F0E6D8', '#8B5A3C'),
  'Corretto': ('#2E4A5A', '#E8F0F4', '#3C7B8B'),
  'Manhattan': ('#4A3D5A', '#EDE4F4', '#6B5C8B'),
  'Nomonym': ('#5A4A2E', '#F4EDE0', '#8B7A3C'),
  'Sloane': ('#2E4A4A', '#E0F4F4', '#3C8B8B'),
  'Pressco': ('#5A2E3D', '#F4E0E8', '#8B3C5C'),
  'Olivo Coffee Culture': ('#4A5A2E', '#EEF4E0', '#7A8B3C'),
  'Arusha': ('#5A4A3D', '#F4EEE4', '#8B7060'),
  'Suno': ('#2E4A44', '#E0F4EE', '#3C8B7A'),
  'Kintsu': ('#4A2E3D', '#F4E0EA', '#8B3C6B'),
  'Maison du caffee': ('#3D4A2E', '#EEF4E0', '#6B8B3C'),
  'Meron': ('#2E3D4A', '#E0EAF4', '#3C6B8B'),
  'Unlabeled': ('#3D3D3D', '#E8E8E8', '#6B6B6B')
}

match = re.search(r'const legacySeedRows = \[(.*?)\];', content, re.DOTALL)
rows_str = match.group(1)
obj_matches = re.findall(r'\{\s*id:\s*\"([^\"]+)\",\s*roaster:\s*\"([^\"]+)\",\s*name:\s*\"([^\"]+)\",\s*origin:\s*\"([^\"]*)\",\s*process:\s*\"([^\"]*)\",\s*variety:\s*\"([^\"]*)\",\s*notes:\s*\"([^\"]*)\",\s*dose:\s*\"([^\"]*)\",\s*yieldMl:\s*\"([^\"]*)\",\s*time:\s*\"([^\"]*)\",\s*grindSetting:\s*\"([^\"]*)\",\s*roast:\s*\"([^\"]*)\",\s*grinder:\s*\"([^\"]*)\",\s*machine:\s*\"([^\"]*)\"\s*\}', rows_str)

def standardize_variety(v):
    if not v: return v
    v = re.sub(r'\b(gheisa|ghesa|gesha|geisha)\b', 'Geisha', v, flags=re.IGNORECASE)
    v = re.sub(r'\s*\(\s*Geisha\s*\)', '', v, flags=re.IGNORECASE)
    return v.strip()

def standardize_origin(o):
    if not o: return o
    return re.sub(r'\bColumbia\b', 'Colombia', o, flags=re.IGNORECASE)

def migrate_roaster(r):
    return 'Dropshoot' if r == 'First Drop' else r

def escape_kt(s):
    return s.replace('\\', '\\\\').replace('"', '\\"').replace('$', '\\$')

kt_code = '''package com.example.data.seed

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
'''

for idx, (r_name, (bg, text, chip)) in enumerate(roaster_colors.items()):
    kt_code += f'        RoasterEntity(name = "{escape_kt(r_name)}", bgHex = "{bg}", textHex = "{text}", chipHex = "{chip}", orderIndex = {idx}),\n'

kt_code += '''    )

    fun getInitialCoffeesWithRecipes(): List<CoffeeWithRecipes> = listOf(
'''

for idx, row in enumerate(obj_matches):
    c_id, roaster, name, origin, process, variety, notes, dose, yield_ml, time, grind_setting, roast, grinder, machine = row
    roaster = migrate_roaster(roaster)
    variety = standardize_variety(variety)
    origin = standardize_origin(origin)

    kt_code += f'''        CoffeeWithRecipes(
            coffee = CoffeeEntity(
                id = "{escape_kt(c_id)}",
                roaster = "{escape_kt(roaster)}",
                name = "{escape_kt(name)}",
                origin = "{escape_kt(origin)}",
                process = "{escape_kt(process)}",
                variety = "{escape_kt(variety)}",
                notes = "{escape_kt(notes)}"
            ),
            recipes = listOf(
                RecipeEntity(
                    id = "{escape_kt(c_id)}-r1",
                    coffeeId = "{escape_kt(c_id)}",
                    grinder = "{escape_kt(grinder)}",
                    grinderType = "Original",
                    grinderUpgrade = "",
                    machine = "{escape_kt(machine)}",
                    dose = "{escape_kt(dose)}",
                    yieldMl = "{escape_kt(yield_ml)}",
                    time = "{escape_kt(time)}",
                    grindSetting = "{escape_kt(grind_setting)}",
                    roast = "{escape_kt(roast)}",
                    orderIndex = 0
                )
            )
        ),
'''

kt_code += '''    )
}
'''

os.makedirs('app/src/main/java/com/example/data/seed', exist_ok=True)
with open('app/src/main/java/com/example/data/seed/SeedData.kt', 'w') as f:
    f.write(kt_code)

print(f'Successfully wrote SeedData.kt with {len(obj_matches)} coffees and {len(roaster_colors)} roasters.')
