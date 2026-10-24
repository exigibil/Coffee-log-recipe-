import { useState, useEffect, useRef } from "react";

const ROASTER_COLORS = {
  Guido: { bg: "#3D4A3D", text: "#E8E4D8", chip: "#5C6B52" },
  Mabo: { bg: "#5A3A2E", text: "#F0E6D8", chip: "#8B5A3C" },
  Corretto: { bg: "#2E4A5A", text: "#E8F0F4", chip: "#3C7B8B" },
  Manhattan: { bg: "#4A3D5A", text: "#EDE4F4", chip: "#6B5C8B" },
  Nomonym: { bg: "#5A4A2E", text: "#F4EDE0", chip: "#8B7A3C" },
  Sloane: { bg: "#2E4A4A", text: "#E0F4F4", chip: "#3C8B8B" },
  Pressco: { bg: "#5A2E3D", text: "#F4E0E8", chip: "#8B3C5C" },
  "Olivo Coffee Culture": { bg: "#4A5A2E", text: "#EEF4E0", chip: "#7A8B3C" },
  "Dropshoot": { bg: "#2E3D5A", text: "#E0E8F4", chip: "#3C5C8B" },
  Arusha: { bg: "#5A4A3D", text: "#F4EEE4", chip: "#8B7060" },
  Suno: { bg: "#2E4A44", text: "#E0F4EE", chip: "#3C8B7A" },
  Kintsu: { bg: "#4A2E3D", text: "#F4E0EA", chip: "#8B3C6B" },
  "Maison du caffee": { bg: "#3D4A2E", text: "#EEF4E0", chip: "#6B8B3C" },
  Meron: { bg: "#2E3D4A", text: "#E0EAF4", chip: "#3C6B8B" },
  Unlabeled: { bg: "#3D3D3D", text: "#E8E8E8", chip: "#6B6B6B" },
};

const ALL_ROASTERS = [
  "Dropshoot", "Guido", "Mabo", "Corretto", "Manhattan", "Nomonym", "Sloane", "Pressco",
  "Olivo Coffee Culture", "Arusha",
  "Suno", "Kintsu", "Maison du caffee", "Meron",
  "Unlabeled",
];

const COLOR_POOL = [
  { bg: "#4A3D2E", text: "#F4E8D8", chip: "#8B6B3C" },
  { bg: "#2E4A44", text: "#E0F4EE", chip: "#3C8B7A" },
  { bg: "#4A2E3D", text: "#F4E0EA", chip: "#8B3C6B" },
  { bg: "#3D4A2E", text: "#EEF4E0", chip: "#6B8B3C" },
  { bg: "#2E3D4A", text: "#E0EAF4", chip: "#3C6B8B" },
];

function colorForRoaster(name, existingCount) {
  return COLOR_POOL[existingCount % COLOR_POOL.length];
}

// ---------------------------------------------------------------------------
// STORAGE
// This app works two ways with zero config changes:
//  1. Inside a Claude.ai artifact, where window.storage (Claude's key/value API)
//     is available — it's used automatically.
//  2. As a standalone app (e.g. deployed from Replit), where window.storage does
//     not exist — it falls back to the browser's localStorage automatically.
// Either way, data is saved to THIS device/browser only. To move your log to a
// new phone or computer, use Export (below) on the old device and Import on the
// new one — see the Export/Import buttons in the toolbar.
// ---------------------------------------------------------------------------
const storage = {
  async get(key) {
    try {
      if (typeof window !== "undefined" && window.storage && typeof window.storage.get === "function") {
        const res = await window.storage.get(key);
        return res ? res.value : null;
      }
    } catch (e) {
      // fall through to localStorage
    }
    try {
      return window.localStorage.getItem(key);
    } catch (e) {
      return null;
    }
  },
  async set(key, value) {
    try {
      if (typeof window !== "undefined" && window.storage && typeof window.storage.set === "function") {
        await window.storage.set(key, value);
        return true;
      }
    } catch (e) {
      // fall through to localStorage
    }
    try {
      window.localStorage.setItem(key, value);
      return true;
    } catch (e) {
      return false;
    }
  },
};

// Original flat seed rows (one recipe per coffee), kept exactly as before.
// These get converted into the new coffee+recipes shape by normalizeCoffee() below,
// so the raw data below never has to be hand-retyped when the data model changes.
const legacySeedRows = [
  { id: "c1", roaster: "Guido", name: "Kenya Kagumo", origin: "Kenya · Kirinyaga, Central Highlands, 1600–1800m", process: "Washed", variety: "Batian, Ruiru 11, SL28, SL34", notes: "Almond, blackberry, pomegranate. Farm/grower: Mutira Farmers Co-operative.", dose: "18.2", yieldMl: "40", time: "27", grindSetting: "1.2 (card) / 1.7 (earlier note)", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c2", roaster: "Guido", name: "William Segura", origin: "Costa Rica · Tarrazu, 1750m", process: "Thermal Fermentation", variety: "Catuai", notes: "Cherry, currant. Farmer: William Segura.", dose: "18.2", yieldMl: "40", time: "28", grindSetting: "1.5", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c7", roaster: "Guido", name: "Idido", origin: "Ethiopia · Yirgacheffe, Washing Station: Idido, 2200m", process: "Natural", variety: "Heirloom", notes: "White peach, cantaloupe, lemon jelly beans.", dose: "18.2 or 18.4", yieldMl: "40", time: "29", grindSetting: "1.4 (or 2)", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c9", roaster: "Guido", name: "Kenya Kiambu", origin: "Kenya · Kiambu, 1600–1800m", process: "Washed", variety: "Batian, SL28, SL34, Ruiru 11", notes: "Currant, pomegranate, rose tea. Farm: Wamuguma.", dose: "18.5", yieldMl: "40", time: "—", grindSetting: "1.3", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c10", roaster: "Mabo", name: "Kagunyu", origin: "Kenya · Nyeri, 1500–1800m", process: "Washed", variety: "SL28, SL34", notes: "Blackcurrant, hibiscus, citrus, low body, high acidity, high sweetness. Washing Station: Kagunyu Wet Mill. Roast profile: Omni Light.", dose: "18.2", yieldMl: "40", time: "—", grindSetting: "1.2", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c12", roaster: "Guido", name: "Gerse", origin: "Ethiopia · Yirgacheffe, Gerse, 2050–2500m", process: "Natural", variety: "Heirloom", notes: "Strawberry, raspberry, nectarine. Grower: local farmers.", dose: "18.2 or 18.4", yieldMl: "40", time: "—", grindSetting: "1.1 or 1.2", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c20", roaster: "Guido", name: "Bule Hora", origin: "Ethiopia · Oromia, Guji Zone, 1850–2150m", process: "Washed", variety: "Badessa, Wolichu, Kudhume, 74110, 74158, 74112", notes: "Watermelon, chamomile, apricot. Grower: Gedeo & Oromo groups.", dose: "18.2 or 18.3", yieldMl: "40", time: "—", grindSetting: "0.8, tested 1.1", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c21", roaster: "Guido", name: "Perla Negra", origin: "Costa Rica · Sabanilla de Alajuela, Central Valley, 1500m", process: "Natural", variety: "Caturra & Catuai", notes: "Vanilla, blackberry, dark chocolate. Processing Station: Las Lajas Micromill.", dose: "18.4", yieldMl: "40", time: "—", grindSetting: "0.9", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c23", roaster: "Guido", name: "Burundi Kanovera", origin: "Burundi · Bubanza, Musigati, 1650–1750m", process: "Washed", variety: "Bourbon", notes: "Cherry, oolong tea. Grower: Kanovera co-operative.", dose: "18.2 or 18.3", yieldMl: "40", time: "27", grindSetting: "1.9", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c3", roaster: "Mabo", name: "Bench Maji", origin: "Ethiopia · Bench Maji Zone, 1900–2000m", process: "Washed", variety: "Heirloom", notes: "Green tea, apricot, high body, high sweetness", dose: "18.2", yieldMl: "40", time: "27", grindSetting: "1.2", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c4", roaster: "Mabo", name: "Nazimu (Abamecha)", origin: "Ethiopia", process: "Honey", variety: "Heirloom", notes: "Apricot, pear, orange (past feature lot)", dose: "18.2", yieldMl: "40", time: "33", grindSetting: "2.1", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c5", roaster: "Mabo", name: "El Eden", origin: "Peru · La Palestina, near Ecuador border, 1620–1920m", process: "Washed, double semi-anaerobic fermentation", variety: "", notes: "Clean, complex profile.", dose: "18.2", yieldMl: "40", time: "28", grindSetting: "1.3", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c6", roaster: "Mabo", name: "Addis", origin: "Ethiopia", process: "—", variety: "", notes: "", dose: "18.2", yieldMl: "40", time: "33", grindSetting: "1.3", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c8", roaster: "Mabo", name: "Condor Project", origin: "Colombia · Tolima/Huila, 1650–1900m", process: "Washed", variety: "Caturra, Castillo", notes: "Vanilla, caramel, orange, mandarin, high body", dose: "18.2", yieldMl: "40", time: "35", grindSetting: "1.1", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c11", roaster: "Guido", name: "La Prosperidad", origin: "Peru · San Ignacio, Cajamarca, 1700–1950m (Vision line)", process: "Extended Fermentation", variety: "Geisha", notes: "Jasmine, apricot, white tea. Grower: La Prosperidad Co-operative.", dose: "18.4 or 18.5", yieldMl: "40", time: "26–28", grindSetting: "0.4–0.6", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c13", roaster: "Nomonym", name: "Volcán Azul, Alejo Castro", origin: "Costa Rica · Poás Volcano, Central Valley, 1600m", process: "Natural", variety: "Geisha", notes: "Blood orange, begonia, white tea. Farm: Volcán Azul (Kahle family).", dose: "18.3 or 18.4", yieldMl: "38", time: "—", grindSetting: "0.9", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c14", roaster: "Mabo", name: "La Prada", origin: "Colombia", process: "—", variety: "Geisha (Gesha)", notes: "", dose: "18.2", yieldMl: "40", time: "—", grindSetting: "1.2", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c15", roaster: "Mabo", name: "Miramundo", origin: "Guatemala", process: "—", variety: "Red Pacamara", notes: "Big body, chocolate, red fruit", dose: "18.4 or 18.2", yieldMl: "40", time: "—", grindSetting: "1.4", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c16", roaster: "Mabo", name: "Awata Mesina", origin: "Ethiopia · Guji Adola, 1800–1900m", process: "Natural", variety: "Heirloom", notes: "Apricot, rose, bergamot, dried strawberry, mango, jasmine, honey", dose: "18.4 or 18.2", yieldMl: "40", time: "28", grindSetting: "1.2", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c17", roaster: "Corretto", name: "Brunca", origin: "Costa Rica · Brunca", process: "—", variety: "", notes: "", dose: "18.4 or 18.2", yieldMl: "40", time: "—", grindSetting: "0.6", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c18", roaster: "Guido", name: "Yirgacheffe, Halo Beriti", origin: "Ethiopia · Yirgacheffe", process: "Washed", variety: "", notes: "Jasmine, lemon, bergamot, very clean acidity", dose: "18.3 or 18.4", yieldMl: "40", time: "—", grindSetting: "0.6", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c19", roaster: "Sloane", name: "Kindeng", origin: "Papua New Guinea · Jikawa, Western Highlands, 1520–1770m", process: "Natural", variety: "Arusha, Bourbon, Typica", notes: "Baked berries, raisins, molasses, milk candy, heavy body. Farm/Producer: Kindeng Dry Mill.", dose: "18.2 or 18.3", yieldMl: "40", time: "27", grindSetting: "0.8", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c22", roaster: "Manhattan", name: "Janson 442", origin: "Panama · Volcán, Chiriquí", process: "Washed", variety: "Green Tip Geisha (Gesha)", notes: "Lavender, violets, citron, juicy round mouthfeel. Producer: The Janson Family.", dose: "18.3", yieldMl: "41", time: "—", grindSetting: "0.8", roast: "light, filter", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c24", roaster: "Manhattan", name: "Rodolfo Ruffatti", origin: "El Salvador · Finca El Salvador, Santa Ana, ~1650m", process: "—", variety: "", notes: "", dose: "18.2", yieldMl: "40", time: "27", grindSetting: "1.4 or 1.5", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c25", roaster: "Guido", name: "Tesalia Teruel", origin: "Colombia · Huila, 1600–1750m", process: "Washed", variety: "Tabi, Castillo, Caturra", notes: "Pecan, marzipan, mandarine. Producer: small local producers.", dose: "18.2", yieldMl: "40", time: "24–25", grindSetting: "—", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c26", roaster: "Guido", name: "Bali Karana", origin: "Indonesia · Kintamani, 1200m", process: "Natural", variety: "S795, Kartika", notes: "Orange blossom, mango, passion fruit.", dose: "18.2", yieldMl: "40", time: "—", grindSetting: "0.7", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c27", roaster: "Guido", name: "San Ignacio", origin: "Peru · La Coipa district, 1750–2000m", process: "Washed", variety: "Catuai, Pache, Caturra", notes: "Caramel, chocolate cookie, linden. Farm: La Coipa.", dose: "18.2", yieldMl: "40", time: "—", grindSetting: "0.7", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c28", roaster: "Guido", name: "Kercha", origin: "Ethiopia · Guji Zone, 1900–2050m", process: "Natural/Dry", variety: "Heirloom", notes: "Orange, red wine, caramel. Grower: Small Holder Farmers.", dose: "18.2", yieldMl: "40", time: "—", grindSetting: "2.2–2.5", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c29", roaster: "Guido", name: "Koke Shalaye", origin: "Ethiopia · Yirgacheffe, Koke Shalaye, 1973m (Vision, 200g)", process: "Super Natural", variety: "Heirloom Varieties", notes: "Raspberry, strawberry, honey. Washing Station: Tellia CWS.", dose: "18.5", yieldMl: "40", time: "—", grindSetting: "2.25", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c30", roaster: "Guido", name: "Gure Kesso", origin: "Ethiopia · Gera, Jimma Zone, 2100–2150m", process: "Washed", variety: "Predominantly JARC 74112", notes: "Chamomile, clementine, yogurt cake.", dose: "18.2", yieldMl: "40", time: "—", grindSetting: "2.15", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c31", roaster: "Guido", name: "Nesru", origin: "Ethiopia · Jimma Zone, Oromia, 1950–2000m", process: "Natural", variety: "JARC 74110", notes: "Raspberry, fig, candied mango. Farmer: Nesru Aba Nura.", dose: "18.2", yieldMl: "40", time: "—", grindSetting: "2", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c32", roaster: "Guido", name: "Daniel Chilcon", origin: "Peru · El Diamante, San José de Lourdes, Cajamarca, 1700–1900m", process: "Washed", variety: "Caturra", notes: "Black honey, molasses, mango. Farmer: Daniel Chilcon.", dose: "18.4", yieldMl: "40", time: "—", grindSetting: "1.5, with sita", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c33", roaster: "Guido", name: "Perfiles", origin: "Peru · Chirinos, Cajamarca, 1900–2050m", process: "Natural/Dry", variety: "Bourbon, Caturra", notes: "Pomelo, apricot, dark cherry. Grower: Perfiles co-operative.", dose: "18.3", yieldMl: "40", time: "—", grindSetting: "1.2", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c34", roaster: "Guido", name: "Getuya", origin: "Kenya · Kirinyaga, 1540m", process: "Washed", variety: "Batian, SL28, SL34, Ruiru 11", notes: "Toffee, green grape, orange. Farm: Getuya.", dose: "18.3", yieldMl: "40", time: "12–18", grindSetting: "2.13, with sita", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c35", roaster: "Guido", name: "Diego Bermudez", origin: "Colombia · El Tambo, Cauca, 1700–1950m (Vision, 200g)", process: "Washed w/ Thermal Shock", variety: "Castillo", notes: "Raspberry, grenadine, strawberry. Farmer: Diego Bermudez.", dose: "18.2", yieldMl: "40", time: "—", grindSetting: "6.5", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c36", roaster: "Guido", name: "Las Garzas", origin: "Colombia · Planadas, Tolima, 1700–2000m", process: "Natural", variety: "Castillo, Caturra, Colombia", notes: "Tangerine, crème brûlée, elderflower. Grower: Small Holder Farmers.", dose: "18.2", yieldMl: "40", time: "—", grindSetting: "—", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c37", roaster: "Guido", name: "Kabira", origin: "Ethiopia · Agaro, Jimma, 2000–2100m", process: "Natural", variety: "74110, 74112 & Heirloom", notes: "Grapefruit, raspberry, linden. Farm: Kabira.", dose: "18.2", yieldMl: "40", time: "—", grindSetting: "2.2–2.4", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c38", roaster: "Guido", name: "Manos Juntas", origin: "Colombia · Cauca, 1400–2000m", process: "Natural", variety: "Castillo", notes: "Eucalyptus, fig, walnut. Processing Station: Manos Juntas Micromill.", dose: "18.2", yieldMl: "40", time: "—", grindSetting: "1.3, with sita", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c39", roaster: "Guido", name: "Putra Gayo", origin: "Indonesia · Aceh, Sumatra, 1400–1650m", process: "Natural", variety: "Ateng, Bor Bor, Catimor, Timor", notes: "Kiwi, lavender, dried blueberry. Producer: Putra Gayo Mill.", dose: "18.5", yieldMl: "40", time: "—", grindSetting: "2.5", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c40", roaster: "Guido", name: "Kindeng (Kegwa Mill)", origin: "Papua New Guinea · Western Highlands, 1520–1770m", process: "Natural", variety: "Arusha, Bourbon, Typica", notes: "Goji, Skittles, kiwi. Processing Station: Kegwa Mill.", dose: "18.2 or 18.3", yieldMl: "40", time: "—", grindSetting: "0.8", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c41", roaster: "Guido", name: "El Encanto Gesha", origin: "Colombia · Pitalito, Huila, 1650m (Vision, 200g)", process: "Natural", variety: "Gesha", notes: "Candy, raspberry, ganache. Farm: El Encanto.", dose: "18.2", yieldMl: "40", time: "29 or 35", grindSetting: "2.5–2.75", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c42", roaster: "Pressco", name: "Etiopia Bogalech", origin: "Ethiopia · 2200m", process: "Natural", variety: "74110 & 74112", notes: "Apricot, orange, coconut.", dose: "18.2", yieldMl: "40", time: "—", grindSetting: "2.2 or 2.6", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c43", roaster: "Pressco", name: "Etiopia Idido", origin: "Ethiopia · 2050m", process: "Anaerobic Natural", variety: "Heirloom", notes: "Blueberry, mango, cherries.", dose: "18.4", yieldMl: "40", time: "—", grindSetting: "1.3 or 1.5", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c44", roaster: "Meron", name: "Panama Don Pepe", origin: "Panama · Volcán Barú, 1900m", process: "Washed", variety: "Catuai", notes: "Citrus, honey, floral, tropical fruit. Producer: Don Pepe Estate. Cup score 85–88.", dose: "18.2", yieldMl: "40", time: "28", grindSetting: "1.7 or 1.8", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c45", roaster: "Maison du caffee", name: "Columbia Supremo, EP Cauca Popayán", origin: "Colombia · Cauca, 1400–1800m", process: "Washed", variety: "Caturra", notes: "Black tea, dark chocolate, red cherries, cloves, tobacco. Medium acidity.", dose: "18.2", yieldMl: "40", time: "28", grindSetting: "3–3.6", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c46", roaster: "Kintsu", name: "Peru Gesha, Las Pirias, Chirinos", origin: "Peru · Las Pirias, Chirinos", process: "Washed", variety: "Gesha", notes: "Jasmine, tangerine, peach, bergamot. Farm/Producer: Eli Espinoza.", dose: "—", yieldMl: "40", time: "22–30", grindSetting: "1.1–1.2", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c47", roaster: "Sloane", name: "Colombia La Cristalina", origin: "Colombia · Caldas, 1650m", process: "Natural", variety: "Bourbon", notes: "Violets, vanilla, raspberry, blood orange, molasses. Farm: La Cristalina. Producer: Luis Jose Valdes.", dose: "—", yieldMl: "—", time: "—", grindSetting: "1.8", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c48", roaster: "Suno", name: "Gedeb Lalesa", origin: "Ethiopia · Gedeb, Gedeo, 2200masl", process: "Heirloom Natural", variety: "Heirloom", notes: "Coconut, bergamot, stone fruit, red fruit, grapefruit. Producer: Lalesa drying station, Ephtah Speciality Coffee. Harvested 2025.", dose: "18.2", yieldMl: "—", time: "23 or 31", grindSetting: "6.25 or 6.6", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c49", roaster: "Olivo Coffee Culture", name: "Tima Shakiso", origin: "Ethiopia · Hangadhi, Shakiso, 2000–2150m", process: "Natural", variety: "JARO varieties, Local Landraces", notes: "Milk chocolate, rose, strawberries. Harvest Oct–Jan.", dose: "18.5", yieldMl: "—", time: "—", grindSetting: "2.7, sita 17-18", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c50", roaster: "Olivo Coffee Culture", name: "Imbalu", origin: "Uganda · Mbale, Mount Elgon, 1800–2200m", process: "Natural", variety: "Nyasaland, SL14, SL28", notes: "Blood orange, muscovado sugar. Harvest Oct–Nov.", dose: "18.2", yieldMl: "40", time: "27–30", grindSetting: "5.15–5", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c51", roaster: "Dropshoot", name: "Costa Rica Volcancito, Alejo Castro", origin: "Costa Rica · Volcán Azul, 1500m (Discovery line)", process: "Natural", variety: "Caturra", notes: "Chocolate, ripe apple, caramel, honey. Score 85.25. Farmer: Alejo Castro Kahle.", dose: "18.2", yieldMl: "40", time: "28", grindSetting: "4.25", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c52", roaster: "Dropshoot", name: "Guatemala, Finca Las Brisas", origin: "Guatemala · 1700m (Foundation line)", process: "Washed", variety: "Pache, Catuai", notes: "Plum, chocolate, pecan. Score 84.50. Farmer: Marvin Carias.", dose: "18.2", yieldMl: "40", time: "30–35", grindSetting: "4.25–4.5", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c53", roaster: "Dropshoot", name: "Etiopia Kafa", origin: "Ethiopia · 2000–2200m (Single Origin)", process: "Natural", variety: "Heirloom", notes: "Nectarine, cherries, caramel, milk chocolate. Score ~85. Farmer: Israel Degfa.", dose: "18.2", yieldMl: "40", time: "26–27", grindSetting: "5.5–6", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c54", roaster: "Arusha", name: "Tanzania Acacia", origin: "Tanzania · Karatu, 1750–1900m", process: "Natural", variety: "Kent", notes: "Apple, black cherries, chocolate with strawberries. Farmer: Leon Christianakis. Farm: Acacia Hills.", dose: "18.2", yieldMl: "—", time: "—", grindSetting: "2", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c55", roaster: "Arusha", name: "Mexic Monte Azul", origin: "Mexico · Veracruz, 1100–1400m", process: "Natural", variety: "Bourbon, Caturra, Mundo Novo", notes: "Crème brûlée, milk chocolate, caramel, pecans. Farm: Monte Azul.", dose: "18.2", yieldMl: "40", time: "28", grindSetting: "5.5", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c56", roaster: "Arusha", name: "Honduras Matazano", origin: "Honduras · Montecillos, 1450–1600m", process: "Natural, dried", variety: "Icafe-90, Catuai", notes: "Mango, cantaloupe, black gooseberries. Farmer: Mario Samuel Mejía Rodríguez.", dose: "18.2", yieldMl: "40", time: "32", grindSetting: "1.3", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c57", roaster: "Arusha", name: "Rwanda Musozi", origin: "Rwanda · Gaseke, Rwamatamu's Mbare, 1790–2000m", process: "Natural", variety: "Red Bourbon", notes: "Strawberry, pomelo, black tea, red apple.", dose: "18.2", yieldMl: "40", time: "23 or 32", grindSetting: "6", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c58", roaster: "Arusha", name: "Etiopia Niguse", origin: "Ethiopia · Yirgacheffe, Jilo, 2150m", process: "Natural", variety: "—", notes: "Nectarine, almonds, green tea, jasmine. Farm: Niguse.", dose: "18.2", yieldMl: "40", time: "27–29", grindSetting: "1.8–1.9", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c59", roaster: "Arusha", name: "El Salvador Jasper", origin: "El Salvador · Los Pirineos, 1300–1600m", process: "Natural", variety: "Bourbon", notes: "Raspberry, strawberry chocolate, cherry jam, orange blossom. Project Origin coordinated by Gaspi Sostric.", dose: "18.2", yieldMl: "40", time: "28", grindSetting: "0.5", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c60", roaster: "Arusha", name: "El Salvador Acalem", origin: "El Salvador · Morazán, Jocoaitique, 1200m", process: "Natural", variety: "Cuscatleco", notes: "Melissa, grapefruit, hambe, cuscuta. Farm: Acalem.", dose: "18.2", yieldMl: "40", time: "28", grindSetting: "2.5", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
  { id: "c61", roaster: "Arusha", name: "Etiopia Hambela", origin: "Ethiopia · Gedeo, district Hambela, 2000–2300m", process: "Natural/dry", variety: "Heirloom", notes: "Chamomile, green tea, apricot, strawberries.", dose: "18.2", yieldMl: "—", time: "—", grindSetting: "2.1", roast: "Espresso", grinder: "Mignon Specialita", machine: "Lelit Anna" },
];

function blankRecipe(idSuffix) {
  return {
    id: "r" + Date.now() + "-" + idSuffix,
    grinder: "",
    grinderType: "Original", // "Original" | "Upgrade"
    grinderUpgrade: "", // free text, only meaningful when grinderType === "Upgrade"
    machine: "",
    dose: "",
    yieldMl: "40",
    time: "",
    grindSetting: "",
    roast: "Espresso",
  };
}

// Accepts either the new { ...coffee, recipes: [...] } shape (passed through as-is)
// or an old flat one-recipe-per-row shape (auto-converted). This lets both the
// bundled seed data, anything previously saved in storage, AND imported files
// load safely.
// ---------------------------------------------------------------------------
// SPELLING STANDARDIZATION
// The same coffee gets written differently by different roasters and on
// different bags (Geisha / Gesha / Gheisa / Ghesa, Colombia / Columbia).
// These rules force everything to a single canonical spelling so the table
// stays consistent no matter how it was typed in or imported.
// ---------------------------------------------------------------------------
function standardizeVarietyText(text) {
  if (!text) return text;
  return text
    // any spelling of the variety -> the single canonical spelling "Geisha"
    .replace(/\b(gheisa|ghesa|gesha|geisha)\b/gi, "Geisha")
    // drop a now-redundant parenthetical duplicate, e.g. "Geisha (Geisha)" -> "Geisha"
    .replace(/\s*\(\s*Geisha\s*\)/gi, "")
    .trim();
}

function standardizeOriginText(text) {
  if (!text) return text;
  return text.replace(/\bColumbia\b/gi, "Colombia");
}

// ---------------------------------------------------------------------------
// ROASTER RENAME MIGRATION
// When a roaster is renamed in the source code (e.g. "First Drop" -> "Dropshoot"),
// anything already saved in storage under the old name needs to be migrated too,
// or it will keep showing the stale name after reload. Add an entry here any
// time a roaster gets renamed.
// ---------------------------------------------------------------------------
const ROASTER_RENAME_MAP = {
  "First Drop": "Dropshoot",
};

function migrateRoasterName(name) {
  return ROASTER_RENAME_MAP[name] || name;
}

function standardizeCoffeeText(coffee) {
  return {
    ...coffee,
    roaster: migrateRoasterName(coffee.roaster),
    variety: standardizeVarietyText(coffee.variety),
    origin: standardizeOriginText(coffee.origin),
  };
}

function normalizeCoffee(item) {
  if (item && Array.isArray(item.recipes)) return standardizeCoffeeText(item);
  return standardizeCoffeeText({
    id: item.id,
    roaster: item.roaster,
    name: item.name,
    origin: item.origin,
    process: item.process,
    variety: item.variety,
    notes: item.notes,
    recipes: [
      {
        id: (item.id || "c") + "-r1",
        grinder: item.grinder || "",
        grinderType: "Original",
        grinderUpgrade: "",
        machine: item.machine || "",
        dose: item.dose || "",
        yieldMl: item.yieldMl || "",
        time: item.time || "",
        grindSetting: item.grindSetting || "",
        roast: item.roast || "",
      },
    ],
  });
}

const seedData = legacySeedRows.map(normalizeCoffee);

// ---------------------------------------------------------------------------
// EXPORT / IMPORT HELPERS
// ---------------------------------------------------------------------------
function dateStamp() {
  return new Date().toISOString().slice(0, 10);
}

function downloadFile(filename, content, mime) {
  const blob = new Blob([content], { type: mime });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);
}

const CSV_COLUMNS = [
  "roaster", "name", "origin", "process", "variety", "notes",
  "grinder", "grinderType", "grinderUpgrade", "machine",
  "dose", "yieldMl", "time", "grindSetting", "roast",
];

function csvEscape(val) {
  const s = (val ?? "").toString();
  if (/[",\n]/.test(s)) {
    return '"' + s.replace(/"/g, '""') + '"';
  }
  return s;
}

// Small hand-rolled CSV parser (handles quoted fields, embedded commas/newlines,
// and escaped quotes) so the app has no external dependency for round-tripping
// data through Excel / Google Sheets / Numbers.
function parseCSV(text) {
  const rows = [];
  let row = [];
  let field = "";
  let inQuotes = false;
  for (let i = 0; i < text.length; i++) {
    const c = text[i];
    if (inQuotes) {
      if (c === '"') {
        if (text[i + 1] === '"') {
          field += '"';
          i++;
        } else {
          inQuotes = false;
        }
      } else {
        field += c;
      }
    } else if (c === '"') {
      inQuotes = true;
    } else if (c === ",") {
      row.push(field);
      field = "";
    } else if (c === "\n") {
      row.push(field);
      rows.push(row);
      row = [];
      field = "";
    } else if (c === "\r") {
      // skip, \n handles the line break
    } else {
      field += c;
    }
  }
  if (field.length || row.length) {
    row.push(field);
    rows.push(row);
  }
  return rows.filter((r) => !(r.length === 1 && r[0] === ""));
}

function EditableCell({ value, onChange, multiline, width }) {
  const [editing, setEditing] = useState(false);
  const [temp, setTemp] = useState(value);
  const ref = useRef(null);

  useEffect(() => setTemp(value), [value]);
  useEffect(() => {
    if (editing && ref.current) {
      ref.current.focus();
      ref.current.select?.();
    }
  }, [editing]);

  const commit = () => {
    setEditing(false);
    if (temp !== value) onChange(temp);
  };

  if (editing) {
    return multiline ? (
      <textarea
        ref={ref}
        value={temp}
        onChange={(e) => setTemp(e.target.value)}
        onBlur={commit}
        onKeyDown={(e) => {
          if (e.key === "Enter" && !e.shiftKey) { e.preventDefault(); commit(); }
          if (e.key === "Escape") { setTemp(value); setEditing(false); }
        }}
        style={{ width: width || "100%", minHeight: 44, resize: "vertical" }}
        className="cell-input"
      />
    ) : (
      <input
        ref={ref}
        value={temp}
        onChange={(e) => setTemp(e.target.value)}
        onBlur={commit}
        onKeyDown={(e) => {
          if (e.key === "Enter") commit();
          if (e.key === "Escape") { setTemp(value); setEditing(false); }
        }}
        style={{ width: width || "100%" }}
        className="cell-input"
      />
    );
  }

  return (
    <div onClick={() => setEditing(true)} className="cell-display" title="Tap to edit">
      {value || <span className="cell-placeholder">—</span>}
    </div>
  );
}

function RoasterSelect({ value, colors, roasters, onChange }) {
  return (
    <select
      className="roaster-chip"
      style={{ background: colors.chip, color: colors.text }}
      value={value}
      onChange={(e) => onChange(e.target.value)}
      title="Change roaster"
    >
      {roasters.map((r) => (
        <option key={r} value={r} style={{ background: "#2B2823", color: "#E8E4D8" }}>
          {r}
        </option>
      ))}
      <option value="__add_new__" style={{ background: "#2B2823", color: "#C9A876" }}>
        + Add new roaster…
      </option>
    </select>
  );
}

function AddRoasterModal({ onConfirm, onClose }) {
  const [name, setName] = useState("");
  const inputRef = useRef(null);
  useEffect(() => {
    inputRef.current?.focus();
  }, []);
  return (
    <div className="modal-overlay" onClick={onClose}>
      <div className="modal-box" onClick={(e) => e.stopPropagation()}>
        <h2>New roaster</h2>
        <input
          ref={inputRef}
          type="text"
          placeholder="Roaster name"
          value={name}
          onChange={(e) => setName(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Enter") onConfirm(name);
            if (e.key === "Escape") onClose();
          }}
        />
        <div className="modal-actions">
          <button className="btn primary" style={{ flex: 1 }} onClick={() => onConfirm(name)}>Add roaster</button>
          <button className="btn ghost" onClick={onClose}>Cancel</button>
        </div>
      </div>
    </div>
  );
}

function RoasterManageRow({ name, count, color, onRename, onDelete }) {
  const [editing, setEditing] = useState(false);
  const [temp, setTemp] = useState(name);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const inputRef = useRef(null);

  useEffect(() => setTemp(name), [name]);
  useEffect(() => {
    if (editing && inputRef.current) {
      inputRef.current.focus();
      inputRef.current.select();
    }
  }, [editing]);

  const commitRename = () => {
    setEditing(false);
    const trimmed = temp.trim();
    if (trimmed && trimmed !== name) onRename(name, trimmed);
    else setTemp(name);
  };

  return (
    <div className="roaster-manage-row">
      {editing ? (
        <input
          ref={inputRef}
          type="text"
          className="roaster-rename-input"
          value={temp}
          onChange={(e) => setTemp(e.target.value)}
          onBlur={commitRename}
          onKeyDown={(e) => {
            if (e.key === "Enter") commitRename();
            if (e.key === "Escape") { setTemp(name); setEditing(false); }
          }}
        />
      ) : (
        <span
          className="roaster-chip"
          style={{ background: color.chip, color: color.text }}
          onClick={() => setEditing(true)}
          title="Tap to rename"
        >
          {name}
        </span>
      )}
      <span className="roaster-count">{count} coffee{count === 1 ? "" : "s"}</span>
      {confirmDelete ? (
        <>
          <button className="btn danger" onClick={() => { onDelete(name); setConfirmDelete(false); }}>Confirm</button>
          <button className="btn ghost" onClick={() => setConfirmDelete(false)}>Cancel</button>
        </>
      ) : (
        <button className="icon-btn danger" title="Delete roaster" onClick={() => setConfirmDelete(true)}>✕</button>
      )}
    </div>
  );
}

function ManageRoastersModal({ roasters, rows, colors, onDelete, onAdd, onRename, onClose }) {
  const [newName, setNewName] = useState("");

  const submitAdd = () => {
    const trimmed = newName.trim();
    if (!trimmed) return;
    onAdd(trimmed);
    setNewName("");
  };

  return (
    <div className="modal-overlay" onClick={onClose}>
      <div className="modal-box" onClick={(e) => e.stopPropagation()}>
        <h2>Manage roasters</h2>
        <p className="hint">
          Tap a name to rename it — everything using that roaster updates too. Renaming to an
          existing roaster merges the two. Deleting moves its coffees to "Unlabeled".
        </p>
        <div className="roaster-manage-list">
          {roasters.map((r) => (
            <RoasterManageRow
              key={r}
              name={r}
              count={rows.filter((row) => row.roaster === r).length}
              color={colors[r] || COLOR_POOL[0]}
              onRename={onRename}
              onDelete={onDelete}
            />
          ))}
        </div>
        <div style={{ display: "flex", gap: 8, marginTop: 14 }}>
          <input
            type="text"
            placeholder="New roaster name"
            value={newName}
            onChange={(e) => setNewName(e.target.value)}
            onKeyDown={(e) => { if (e.key === "Enter") submitAdd(); }}
          />
          <button className="btn primary" onClick={submitAdd}>Add</button>
        </div>
        <div className="modal-actions">
          <button className="btn ghost" style={{ flex: 1 }} onClick={onClose}>Done</button>
        </div>
      </div>
    </div>
  );
}

async function copyToClipboard(text) {
  try {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      await navigator.clipboard.writeText(text);
      return true;
    }
  } catch (e) {}
  try {
    const ta = document.createElement("textarea");
    ta.value = text;
    ta.style.position = "fixed";
    ta.style.top = "-1000px";
    ta.style.opacity = "0";
    document.body.appendChild(ta);
    ta.focus();
    ta.select();
    const ok = document.execCommand("copy");
    document.body.removeChild(ta);
    return ok;
  } catch (e) {
    return false;
  }
}

function CopyRecipeModal({ text, onClose }) {
  const [status, setStatus] = useState("idle");
  const taRef = useRef(null);

  useEffect(() => {
    if (taRef.current) {
      taRef.current.focus();
      taRef.current.select();
    }
  }, []);

  const doCopy = async () => {
    const ok = await copyToClipboard(text);
    setStatus(ok ? "copied" : "failed");
    if (taRef.current) {
      taRef.current.focus();
      taRef.current.select();
    }
  };

  return (
    <div className="modal-overlay" onClick={onClose}>
      <div className="modal-box" onClick={(e) => e.stopPropagation()}>
        <h2>Recipe</h2>
        <p className="hint">
          Tap Copy. If your browser blocks it, the text below is already selected — just
          copy it manually (long-press → Copy on mobile) and paste into WhatsApp.
        </p>
        <textarea ref={taRef} readOnly value={text} onFocus={(e) => e.target.select()} />
        <div className="modal-actions">
          <button className="btn primary" style={{ flex: 1 }} onClick={doCopy}>
            {status === "copied" ? "Copied \u2713" : "Copy"}
          </button>
          <button className="btn ghost" onClick={onClose}>Done</button>
        </div>
        {status === "failed" && (
          <p className="hint" style={{ color: "#E0A0A0", marginTop: 8, marginBottom: 0 }}>
            Automatic copy is not available here — the text above is selected, copy it manually.
          </p>
        )}
      </div>
    </div>
  );
}

function AddCoffeeModal({ roasters, defaultRoaster, onConfirm, onClose }) {
  const [form, setForm] = useState({
    roaster: defaultRoaster || roasters[0] || "",
    name: "",
    origin: "",
    process: "",
    variety: "",
    notes: "",
  });
  const nameRef = useRef(null);
  useEffect(() => {
    nameRef.current?.focus();
  }, []);

  const set = (field) => (e) => setForm((f) => ({ ...f, [field]: e.target.value }));

  const submit = () => {
    const trimmedName = form.name.trim();
    if (!trimmedName) {
      nameRef.current?.focus();
      return;
    }
    onConfirm({ ...form, name: trimmedName });
  };

  return (
    <div className="modal-overlay" onClick={onClose}>
      <div className="modal-box" onClick={(e) => e.stopPropagation()}>
        <h2>Add coffee</h2>
        <p className="hint">Fill in what you know now — everything else (grinder, dose, grind size, etc.) can be added as a recipe once the coffee is created.</p>

        <div className="field-label" style={{ marginTop: 0 }}>Roaster</div>
        <select value={form.roaster} onChange={set("roaster")} style={{ width: "100%", marginBottom: 10 }}>
          {roasters.map((r) => (
            <option key={r} value={r}>{r}</option>
          ))}
        </select>

        <div className="field-label">Coffee name *</div>
        <input
          ref={nameRef}
          type="text"
          placeholder="e.g. Kenya Kagumo"
          value={form.name}
          onChange={set("name")}
          onKeyDown={(e) => { if (e.key === "Enter") submit(); if (e.key === "Escape") onClose(); }}
          style={{ marginBottom: 10 }}
        />

        <div className="field-label">Origin</div>
        <input
          type="text"
          placeholder="e.g. Kenya · Kirinyaga, 1600–1800m"
          value={form.origin}
          onChange={set("origin")}
          style={{ marginBottom: 10 }}
        />

        <div className="field-row" style={{ marginBottom: 0 }}>
          <div>
            <div className="field-label">Process</div>
            <input type="text" placeholder="Washed" value={form.process} onChange={set("process")} />
          </div>
          <div>
            <div className="field-label">Variety</div>
            <input type="text" placeholder="Geisha" value={form.variety} onChange={set("variety")} />
          </div>
        </div>

        <div className="field-label">Notes</div>
        <textarea
          placeholder="Tasting notes, farmer, washing station\u2026"
          value={form.notes}
          onChange={set("notes")}
          style={{ minHeight: 70, marginBottom: 0 }}
        />

        <div className="modal-actions">
          <button className="btn primary" style={{ flex: 1 }} onClick={submit}>Add coffee</button>
          <button className="btn ghost" onClick={onClose}>Cancel</button>
        </div>
      </div>
    </div>
  );
}

function ImportModal({ preview, onReplace, onMerge, onClose }) {
  return (
    <div className="modal-overlay" onClick={onClose}>
      <div className="modal-box" onClick={(e) => e.stopPropagation()}>
        <h2>Import "{preview.fileName}"</h2>
        <p className="hint">
          Found {preview.coffees.length} coffee{preview.coffees.length === 1 ? "" : "s"} in this file.
          Choose how to bring it in.
        </p>
        <div className="modal-actions" style={{ flexDirection: "column", alignItems: "stretch" }}>
          <button className="btn primary" onClick={onReplace}>Replace all current data</button>
          <button className="btn" onClick={onMerge}>Merge — add these as new coffees</button>
          <button className="btn ghost" onClick={onClose}>Cancel</button>
        </div>
      </div>
    </div>
  );
}

export default function CoffeeLog() {
  const [coffees, setCoffees] = useState(seedData);
  const [roasters, setRoasters] = useState(ALL_ROASTERS);
  const [roasterColors, setRoasterColors] = useState(ROASTER_COLORS);
  const [loaded, setLoaded] = useState(false);
  const [saveState, setSaveState] = useState("idle");
  const [filter, setFilter] = useState("All");
  const [search, setSearch] = useState("");
  const [view, setView] = useState("cards");
  const saveTimer = useRef(null);
  const [addRoasterOpen, setAddRoasterOpen] = useState(false);
  const [addCoffeeOpen, setAddCoffeeOpen] = useState(false);
  const [manageRoastersOpen, setManageRoastersOpen] = useState(false);
  const [pendingRoasterRowId, setPendingRoasterRowId] = useState(null);
  const [copyPayload, setCopyPayload] = useState(null); // { type: "coffee", coffee } | { type: "recipe", coffee, recipe }
  const [confirmDeleteId, setConfirmDeleteId] = useState(null); // whole-coffee delete
  const [confirmDeleteRecipe, setConfirmDeleteRecipe] = useState(null); // { coffeeId, recipeId }
  const [confirmReset, setConfirmReset] = useState(false);
  const [importPreview, setImportPreview] = useState(null);
  const importInputRef = useRef(null);

  useEffect(() => {
    (async () => {
      try {
        const res = await storage.get("coffee-log:rows");
        if (res) {
          const parsed = JSON.parse(res);
          if (Array.isArray(parsed) && parsed.length) {
            setCoffees(parsed.map(normalizeCoffee));
          }
        }
      } catch (e) {}
      try {
        const res2 = await storage.get("coffee-log:roasters");
        if (res2) {
          const parsedR = JSON.parse(res2);
          if (Array.isArray(parsedR) && parsedR.length) {
            const migratedR = Array.from(new Set(parsedR.map(migrateRoasterName)));
            setRoasters(migratedR);
            const colors = { ...ROASTER_COLORS };
            migratedR.forEach((name, i) => {
              if (!colors[name]) colors[name] = colorForRoaster(name, i);
            });
            setRoasterColors(colors);
          }
        }
      } catch (e) {}
      setLoaded(true);
    })();
  }, []);

  const persist = async () => {
    try {
      await storage.set("coffee-log:rows", JSON.stringify(coffees));
      await storage.set("coffee-log:roasters", JSON.stringify(roasters));
      setSaveState("saved");
      return true;
    } catch (e) {
      setSaveState("idle");
      return false;
    }
  };

  // Autosave shortly after any change
  useEffect(() => {
    if (!loaded) return;
    setSaveState("saving");
    clearTimeout(saveTimer.current);
    saveTimer.current = setTimeout(() => {
      persist();
    }, 500);
    return () => clearTimeout(saveTimer.current);
  }, [coffees, roasters, loaded]);

  // Manual save button — saves immediately, skipping the debounce.
  // This writes your edits to this browser's storage (localStorage when running
  // standalone, or the artifact's storage when running inside Claude.ai). It
  // does not rewrite the seed data in this file's source code, and it does not
  // sync to any other device — use Export/Import for that.
  const saveNow = async () => {
    clearTimeout(saveTimer.current);
    setSaveState("saving");
    await persist();
  };

  const updateCoffeeField = (id, field, value) => {
    const cleaned =
      field === "variety" ? standardizeVarietyText(value) : field === "origin" ? standardizeOriginText(value) : value;
    setCoffees((prev) => prev.map((c) => (c.id === id ? { ...c, [field]: cleaned } : c)));
  };

  const updateRoaster = (id, roaster) => {
    if (roaster === "__add_new__") {
      setPendingRoasterRowId(id);
      setAddRoasterOpen(true);
      return;
    }
    setCoffees((prev) => prev.map((c) => (c.id === id ? { ...c, roaster } : c)));
  };

  const confirmAddRoaster = (rawName) => {
    const trimmed = (rawName || "").trim();
    if (!trimmed) return;
    setRoasters((prev) => (prev.includes(trimmed) ? prev : [...prev, trimmed]));
    setRoasterColors((prev) =>
      prev[trimmed] ? prev : { ...prev, [trimmed]: colorForRoaster(trimmed, Object.keys(prev).length) }
    );
    if (pendingRoasterRowId) {
      setCoffees((prev) => prev.map((c) => (c.id === pendingRoasterRowId ? { ...c, roaster: trimmed } : c)));
    }
    setAddRoasterOpen(false);
    setPendingRoasterRowId(null);
  };

  const addRoasterFromManager = (name) => {
    setRoasters((prev) => (prev.includes(name) ? prev : [...prev, name]));
    setRoasterColors((prev) =>
      prev[name] ? prev : { ...prev, [name]: colorForRoaster(name, Object.keys(prev).length) }
    );
  };

  const deleteRoaster = (name) => {
    setCoffees((prev) => prev.map((c) => (c.roaster === name ? { ...c, roaster: "Unlabeled" } : c)));
    setRoasters((prev) => prev.filter((r) => r !== name));
    setRoasterColors((prev) => {
      const copy = { ...prev };
      delete copy[name];
      return copy;
    });
    if (filter === name) setFilter("All");
  };

  // Renames a roaster everywhere it's used. If the new name already belongs to
  // another roaster, the two are merged (coffees move over, the old entry is
  // dropped) instead of creating a duplicate.
  const renameRoaster = (oldName, newName) => {
    const trimmed = (newName || "").trim();
    if (!trimmed || trimmed === oldName) return;
    const mergingIntoExisting = roasters.includes(trimmed);

    setCoffees((prev) => prev.map((c) => (c.roaster === oldName ? { ...c, roaster: trimmed } : c)));

    setRoasters((prev) => (mergingIntoExisting ? prev.filter((r) => r !== oldName) : prev.map((r) => (r === oldName ? trimmed : r))));

    setRoasterColors((prev) => {
      const copy = { ...prev };
      if (!mergingIntoExisting) {
        copy[trimmed] = copy[oldName] || colorForRoaster(trimmed, Object.keys(copy).length);
      }
      delete copy[oldName];
      return copy;
    });

    if (filter === oldName) setFilter(trimmed);
  };

  const updateRecipe = (coffeeId, recipeId, field, value) => {
    setCoffees((prev) =>
      prev.map((c) =>
        c.id !== coffeeId
          ? c
          : { ...c, recipes: c.recipes.map((r) => (r.id === recipeId ? { ...r, [field]: value } : r)) }
      )
    );
  };

  const addRecipe = (coffeeId) => {
    setCoffees((prev) =>
      prev.map((c) =>
        c.id === coffeeId
          ? { ...c, recipes: [...c.recipes, blankRecipe(c.recipes.length + Math.floor(Math.random() * 999))] }
          : c
      )
    );
  };

  const requestDeleteRecipe = (coffee, recipeId) => {
    if (coffee.recipes.length <= 1) {
      // Last recipe on this coffee — deleting it means deleting the whole coffee.
      setConfirmDeleteId(coffee.id);
    } else {
      setConfirmDeleteRecipe({ coffeeId: coffee.id, recipeId });
    }
  };

  const doDeleteRecipe = (coffeeId, recipeId) => {
    setCoffees((prev) =>
      prev.map((c) => (c.id === coffeeId ? { ...c, recipes: c.recipes.filter((r) => r.id !== recipeId) } : c))
    );
    setConfirmDeleteRecipe(null);
  };

  const buildCoffeeHeader = (coffee) => {
    const lines = [
      `☕ ${coffee.name || "Untitled coffee"}`,
      `Roaster: ${coffee.roaster}`,
      coffee.origin ? `Origin: ${coffee.origin}` : null,
      [coffee.process, coffee.variety].filter(Boolean).join("  ·  Variety: ") || null,
    ].filter(Boolean);
    return lines.join("\n");
  };

  const grinderLabel = (recipe) => {
    const base = recipe.grinder || "Grinder";
    if (recipe.grinderType === "Upgrade") {
      return recipe.grinderUpgrade ? `${base} (Upgrade: ${recipe.grinderUpgrade})` : `${base} (Upgraded)`;
    }
    return `${base} (Original)`;
  };

  const buildRecipeBlock = (recipe) => {
    const lines = [
      `Grinder: ${grinderLabel(recipe)}`,
      recipe.machine ? `Machine: ${recipe.machine}` : null,
      (recipe.dose || recipe.yieldMl)
        ? `Dose: ${recipe.dose || "?"}g → Yield: ${recipe.yieldMl || "?"}ml${recipe.time ? ` (${recipe.time}s)` : ""}`
        : null,
      recipe.grindSetting ? `Grind: ${recipe.grindSetting}` : null,
      recipe.roast ? `Roast: ${recipe.roast}` : null,
    ].filter(Boolean);
    return lines.join("\n");
  };

  const buildRecipeText = (coffee, recipe) => {
    const parts = [buildCoffeeHeader(coffee), "———", buildRecipeBlock(recipe)];
    if (coffee.notes) parts.push("———", `Notes: ${coffee.notes}`);
    return parts.join("\n");
  };

  const buildAllRecipesText = (coffee) => {
    const parts = [buildCoffeeHeader(coffee)];
    coffee.recipes.forEach((r, i) => {
      parts.push("———");
      if (coffee.recipes.length > 1) parts.push(`Recipe ${i + 1}:`);
      parts.push(buildRecipeBlock(r));
    });
    if (coffee.notes) parts.push("———", `Notes: ${coffee.notes}`);
    return parts.join("\n");
  };

  const doDelete = (id) => {
    deleteCoffee(id);
    setConfirmDeleteId(null);
  };

  const deleteCoffee = (id) => {
    setCoffees((prev) => prev.filter((c) => c.id !== id));
  };

  const addCoffee = (form) => {
    const newId = "c" + Date.now();
    setSearch("");
    setFilter("All");
    setCoffees((prev) => [
      ...prev,
      {
        id: newId,
        roaster: form.roaster,
        name: form.name,
        origin: form.origin,
        process: form.process,
        variety: standardizeVarietyText(form.variety),
        notes: form.notes,
        recipes: [blankRecipe("0")],
      },
    ]);
    setAddCoffeeOpen(false);
    setTimeout(() => {
      const el = document.getElementById(`coffee-card-${newId}`);
      if (el) el.scrollIntoView({ behavior: "smooth", block: "center" });
    }, 100);
  };

  const resetSeed = () => {
    setCoffees(seedData);
    setRoasters(ALL_ROASTERS);
    setRoasterColors(ROASTER_COLORS);
    setConfirmReset(false);
  };

  // ---- Export ----
  const exportJSON = () => {
    const payload = {
      app: "coffee-log",
      version: 1,
      exportedAt: new Date().toISOString(),
      coffees,
      roasters,
      roasterColors,
    };
    downloadFile(`coffee-log-${dateStamp()}.json`, JSON.stringify(payload, null, 2), "application/json");
  };

  const exportCSV = () => {
    const rows = [CSV_COLUMNS];
    coffees.forEach((c) => {
      c.recipes.forEach((r) => {
        rows.push([
          c.roaster, c.name, c.origin, c.process, c.variety, c.notes,
          r.grinder, r.grinderType, r.grinderUpgrade, r.machine,
          r.dose, r.yieldMl, r.time, r.grindSetting, r.roast,
        ]);
      });
    });
    const csv = rows.map((r) => r.map(csvEscape).join(",")).join("\n");
    downloadFile(`coffee-log-${dateStamp()}.csv`, csv, "text/csv");
  };

  // ---- Import ----
  const handleImportFileSelected = (e) => {
    const file = e.target.files && e.target.files[0];
    e.target.value = ""; // allow re-selecting the same file later
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      try {
        const text = String(reader.result || "");
        let parsedCoffees, parsedRoasters, parsedColors;

        const looksLikeJSON = file.name.toLowerCase().endsWith(".json") || text.trim().startsWith("{");

        if (looksLikeJSON) {
          const obj = JSON.parse(text);
          const rawCoffees = Array.isArray(obj.coffees) ? obj.coffees : [];
          parsedCoffees = rawCoffees.map(normalizeCoffee);
          parsedRoasters = Array.isArray(obj.roasters) ? Array.from(new Set(obj.roasters.map(migrateRoasterName))) : null;
          parsedColors = obj.roasterColors && typeof obj.roasterColors === "object" ? obj.roasterColors : null;
        } else {
          const rows = parseCSV(text);
          if (!rows.length) throw new Error("Empty CSV");
          const header = rows[0].map((h) => h.trim());
          const dataRows = rows.slice(1);
          const groups = new Map();
          dataRows.forEach((cells) => {
            if (!cells.length || (cells.length === 1 && !cells[0])) return;
            const rec = {};
            header.forEach((h, i) => (rec[h] = cells[i] !== undefined ? cells[i] : ""));
            const key = `${rec.roaster || ""}|||${rec.name || ""}|||${rec.origin || ""}`;
            if (!groups.has(key)) {
              groups.set(key, {
                id: "c" + Date.now() + Math.random().toString(36).slice(2, 8),
                roaster: rec.roaster || "Unlabeled",
                name: rec.name || "Untitled coffee",
                origin: rec.origin || "",
                process: rec.process || "",
                variety: rec.variety || "",
                notes: rec.notes || "",
                recipes: [],
              });
            }
            groups.get(key).recipes.push({
              id: "r" + Date.now() + Math.random().toString(36).slice(2, 8),
              grinder: rec.grinder || "",
              grinderType: rec.grinderType === "Upgrade" ? "Upgrade" : "Original",
              grinderUpgrade: rec.grinderUpgrade || "",
              machine: rec.machine || "",
              dose: rec.dose || "",
              yieldMl: rec.yieldMl || "",
              time: rec.time || "",
              grindSetting: rec.grindSetting || "",
              roast: rec.roast || "",
            });
          });
          parsedCoffees = Array.from(groups.values()).map((c) =>
            c.recipes.length ? c : { ...c, recipes: [blankRecipe("0")] }
          );
          parsedRoasters = null;
          parsedColors = null;
        }

        if (!parsedCoffees.length) {
          alert("No coffees were found in that file.");
          return;
        }

        setImportPreview({ coffees: parsedCoffees, roasters: parsedRoasters, roasterColors: parsedColors, fileName: file.name });
      } catch (err) {
        alert("Could not read this file. Make sure it's a Coffee Log JSON or CSV export.");
      }
    };
    reader.readAsText(file);
  };

  const importedRoasterList = (preview) =>
    preview.roasters && preview.roasters.length
      ? preview.roasters
      : Array.from(new Set(preview.coffees.map((c) => c.roaster)));

  const applyImportReplace = () => {
    if (!importPreview) return;
    const newRoasters = importedRoasterList(importPreview);
    setCoffees(importPreview.coffees);
    setRoasters(newRoasters);
    setRoasterColors(() => {
      const colors = { ...ROASTER_COLORS, ...(importPreview.roasterColors || {}) };
      newRoasters.forEach((name, i) => {
        if (!colors[name]) colors[name] = colorForRoaster(name, i);
      });
      return colors;
    });
    setImportPreview(null);
  };

  const applyImportMerge = () => {
    if (!importPreview) return;
    const incomingRoasters = importedRoasterList(importPreview);
    setCoffees((prev) => [
      ...prev,
      ...importPreview.coffees.map((c) => ({ ...c, id: "c" + Date.now() + Math.random().toString(36).slice(2, 8) })),
    ]);
    setRoasters((prev) => {
      const merged = [...prev];
      incomingRoasters.forEach((r) => { if (!merged.includes(r)) merged.push(r); });
      return merged;
    });
    setRoasterColors((prev) => {
      const colors = { ...prev };
      incomingRoasters.forEach((name) => {
        if (!colors[name]) colors[name] = colorForRoaster(name, Object.keys(colors).length);
      });
      return colors;
    });
    setImportPreview(null);
  };

  const visibleCoffees = coffees
    .filter((c) => filter === "All" || c.roaster === filter)
    .filter((c) => {
      if (!search.trim()) return true;
      const q = search.trim().toLowerCase();
      const coffeeFields = [c.name, c.origin, c.variety, c.notes, c.roaster, c.process];
      const recipeFields = c.recipes.flatMap((r) => [r.grinder, r.machine, r.grinderUpgrade, r.roast]);
      return [...coffeeFields, ...recipeFields].filter(Boolean).some((f) => f.toLowerCase().includes(q));
    })
    .sort((a, b) => {
      if (a.roaster === b.roaster) return 0;
      return roasters.indexOf(a.roaster) - roasters.indexOf(b.roaster);
    });

  const groupedCards = [];
  let lastRoaster = null;
  visibleCoffees.forEach((coffee) => {
    if (coffee.roaster !== lastRoaster) {
      groupedCards.push({ type: "header", roaster: coffee.roaster });
      lastRoaster = coffee.roaster;
    }
    groupedCards.push({ type: "coffee", coffee });
  });

  const tableRows = [];
  visibleCoffees.forEach((coffee) => {
    coffee.recipes.forEach((recipe) => tableRows.push({ coffee, recipe }));
  });

  const colorsFor = (coffee) => roasterColors[coffee.roaster] || COLOR_POOL[0];

  const copyText = copyPayload
    ? copyPayload.type === "coffee"
      ? buildAllRecipesText(copyPayload.coffee)
      : buildRecipeText(copyPayload.coffee, copyPayload.recipe)
    : "";

  return (
    <div className="app-root">
      <style>{`
        .app-root {
          min-height: 100vh;
          background: #211E1A;
          color: #E8E4D8;
          font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
          padding-bottom: 100px;
        }
        .app-header {
          position: sticky;
          top: 0;
          z-index: 10;
          background: #211E1A;
          padding: 20px 16px 12px;
          border-bottom: 1px solid #3A362E;
        }
        .app-title { font-size: 22px; font-weight: 700; margin: 0; display:flex; align-items:center; gap:8px; }
        .save-pill { font-size: 11px; padding: 2px 8px; border-radius: 999px; background:#3A362E; color:#B8AC97; }
        .save-pill.saved { background: #3C5C46; color:#DCEFDF; }
        .storage-note { font-size: 12px; color: #8A8272; margin: 8px 0 0; }
        .toolbar { display:flex; flex-wrap:wrap; gap:8px; margin-top: 12px; align-items:center; }
        .toolbar input[type="text"], .toolbar select {
          background:#2B2823; border:1px solid #3A362E; color:#E8E4D8;
          border-radius: 8px; padding: 8px 10px; font-size: 14px;
        }
        .search-input { flex: 1 1 160px; min-width: 0; }
        .btn {
          background:#3A362E; color:#E8E4D8; border:none; border-radius:8px;
          padding:8px 14px; font-size:14px; cursor:pointer; white-space:nowrap;
        }
        .btn.primary { background:#8B6B3C; color:#211E1A; font-weight:600; }
        .btn.danger { background:#6B3C3C; color:#F4E0E0; }
        .btn.ghost { background:transparent; border:1px solid #3A362E; }
        .view-toggle { display:flex; gap:4px; background:#2B2823; padding:3px; border-radius:10px; border:1px solid #3A362E; }
        .view-toggle .btn { padding: 6px 12px; border-radius: 7px; }
        .roaster-header {
          margin: 20px 16px 8px;
          padding: 6px 12px;
          border-radius: 8px;
          font-size: 12px;
          text-transform: uppercase;
          letter-spacing: 0.05em;
          font-weight: 700;
        }
        .card-list { padding: 0 16px; display:flex; flex-direction:column; gap:10px; }
        .coffee-card {
          background: #2B2823;
          border-radius: 12px;
          padding: 14px;
          border: 1px solid #3A362E;
        }
        .card-top { display:flex; justify-content:space-between; align-items:flex-start; gap:8px; margin-bottom: 8px; }
        .card-actions { display:flex; gap:6px; flex-shrink:0; }
        .icon-btn {
          background: #3A362E; border: none; border-radius: 6px; color:#E8E4D8;
          width: 30px; height: 30px; cursor:pointer; font-size: 14px; line-height:1;
        }
        .icon-btn.danger { background:#5A2E2E; }
        .roaster-chip {
          border: none; border-radius: 999px; padding: 4px 10px; font-size: 12px;
          font-weight: 600; cursor: pointer;
        }
        .roaster-chip-static { cursor:default; }
        .roaster-rename-input {
          background:#211E1A; border:1px solid #8B6B3C; color:#E8E4D8;
          border-radius: 999px; padding: 4px 10px; font-size: 12px; font-weight:600;
        }
        .field-name { font-size: 17px; font-weight: 700; margin-bottom: 2px; }
        .field-origin { font-size: 13px; color: #B8AC97; margin-bottom: 8px; }
        .field-row { display:flex; gap:8px; margin-bottom: 8px; }
        .field-row > div { flex: 1; min-width: 0; }
        .field-label {
          font-size: 10px; text-transform: uppercase; letter-spacing: 0.05em;
          color: #8A8272; margin-bottom: 2px;
        }
        .recipe-grid {
          display: grid; grid-template-columns: repeat(auto-fit, minmax(70px, 1fr));
          gap: 8px;
        }
        .cell-input {
          background: #211E1A; border: 1px solid #8B6B3C; color: #E8E4D8;
          border-radius: 6px; padding: 5px 7px; font-size: 13px; font-family: inherit;
        }
        .cell-display {
          padding: 5px 7px; border-radius: 6px; font-size: 13px; cursor: text;
          min-height: 1.3em; border: 1px solid transparent;
        }
        .cell-display:hover { border-color: #3A362E; background: #211E1A; }
        .cell-placeholder { color: #5A5648; }
        .empty-state { text-align:center; padding: 60px 20px; color:#8A8272; }
        .confirm-bar {
          display:flex; align-items:center; gap:8px; margin-top:10px;
          background:#3A2E2E; padding:8px 10px; border-radius:8px; font-size:13px;
        }
        .confirm-bar span { flex:1; }
        .modal-overlay {
          position: fixed; inset: 0; background: rgba(0,0,0,0.6);
          display:flex; align-items:flex-end; justify-content:center; z-index:50;
        }
        @media (min-width: 640px) {
          .modal-overlay { align-items:center; }
        }
        .modal-box {
          background: #2B2823; color:#E8E4D8; width:100%; max-width: 440px;
          border-radius: 16px 16px 0 0; padding: 20px; max-height:85vh; overflow-y:auto;
        }
        @media (min-width: 640px) {
          .modal-box { border-radius: 16px; }
        }
        .modal-box h2 { margin: 0 0 12px; font-size: 18px; }
        .modal-box input[type="text"], .modal-box textarea {
          width: 100%; background:#211E1A; border:1px solid #3A362E; color:#E8E4D8;
          border-radius:8px; padding:10px; font-size:14px; box-sizing:border-box; font-family: inherit;
        }
        .modal-box textarea { min-height: 220px; font-family: monospace; resize: vertical; }
        .modal-actions { display:flex; gap:8px; margin-top:14px; }
        .hint { font-size:13px; color:#B8AC97; margin-bottom:10px; }
        .roaster-manage-list { display:flex; flex-direction:column; gap:8px; max-height: 320px; overflow-y:auto; }
        .roaster-manage-row { display:flex; align-items:center; gap:8px; }
        .roaster-count { font-size:12px; color:#8A8272; flex:1; }
        .table-wrap {
          overflow-x: auto; margin: 16px; border: 1px solid #3A362E; border-radius: 12px;
        }
        .data-table { border-collapse: collapse; width: 100%; font-size: 13px; min-width: 1300px; }
        .data-table th, .data-table td {
          padding: 8px 10px; border-bottom: 1px solid #3A362E; text-align: left; vertical-align: top;
        }
        .data-table th {
          background: #2B2823; position: sticky; top: 0; font-size: 11px; text-transform: uppercase;
          letter-spacing: 0.04em; color: #B8AC97; white-space: nowrap;
        }
        .data-table tbody tr:hover { background: #262319; }
        .row-actions { display:flex; gap:4px; align-items:center; }
        .recipes-section { margin-top: 10px; padding-top: 10px; border-top: 1px solid #3A362E; }
        .recipes-heading {
          font-size: 10px; text-transform: uppercase; letter-spacing: 0.05em;
          color: #8A8272; margin-bottom: 8px;
        }
        .recipe-block {
          background: #211E1A; border: 1px solid #3A362E; border-radius: 10px;
          padding: 10px; margin-bottom: 10px;
        }
        .recipe-block:last-of-type { margin-bottom: 0; }
        .recipe-block-top { display:flex; align-items:center; gap:8px; margin-bottom: 8px; }
        .recipe-grinder-name { flex: 1; font-weight: 700; font-size: 14px; }
        .grinder-type-select {
          background:#2B2823; border:1px solid #3A362E; color:#E8E4D8; border-radius:8px;
          padding: 5px 8px; font-size: 12px;
        }
        .recipe-actions { display:flex; gap:6px; flex-shrink:0; }
        .add-recipe-btn { width: 100%; margin-top: 4px; }
        .upgrade-note { margin-bottom: 8px; }
      `}</style>

      <div className="app-header">
        <h1 className="app-title">
          ☕ Coffee Log
          <span className={`save-pill ${saveState === "saved" ? "saved" : ""}`}>
            {saveState === "saving" ? "saving\u2026" : saveState === "saved" ? "saved" : ""}
          </span>
        </h1>
        <p className="storage-note">
          Saved on this device only. Before switching phones or computers, tap <strong>Export JSON</strong> here,
          then open this app on the new device and tap <strong>Import</strong>.
        </p>
        <div className="toolbar">
          <input
            type="text"
            className="search-input"
            placeholder="Search roaster, name, origin, process, variety, notes, roast, grinder\u2026"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
          <select value={filter} onChange={(e) => setFilter(e.target.value)}>
            <option value="All">All roasters</option>
            {roasters.map((r) => (
              <option key={r} value={r}>{r}</option>
            ))}
          </select>
          <div className="view-toggle">
            <button className={`btn ${view === "cards" ? "primary" : "ghost"}`} onClick={() => setView("cards")}>Cards</button>
            <button className={`btn ${view === "table" ? "primary" : "ghost"}`} onClick={() => setView("table")}>Table</button>
          </div>
        </div>
        <div className="toolbar">
          <button className="btn primary" onClick={() => setAddCoffeeOpen(true)}>+ Coffee</button>
          <button className="btn" onClick={() => setManageRoastersOpen(true)}>Manage roasters</button>
          <button className="btn primary" onClick={saveNow}>💾 Save</button>
          {confirmReset ? (
            <>
              <button className="btn danger" onClick={resetSeed}>Confirm reset</button>
              <button className="btn ghost" onClick={() => setConfirmReset(false)}>Cancel</button>
            </>
          ) : (
            <button className="btn ghost" onClick={() => setConfirmReset(true)}>Reset to seed data</button>
          )}
        </div>
        <div className="toolbar">
          <button className="btn" onClick={exportJSON} title="Full-fidelity backup — use this to move to a new phone">⬇ Export JSON</button>
          <button className="btn" onClick={exportCSV} title="Flat spreadsheet copy — open in Excel/Sheets">⬇ Export CSV</button>
          <button className="btn primary" onClick={() => importInputRef.current?.click()}>⬆ Import</button>
          <input
            type="file"
            accept=".json,.csv,application/json,text/csv"
            ref={importInputRef}
            style={{ display: "none" }}
            onChange={handleImportFileSelected}
          />
        </div>
      </div>

      {visibleCoffees.length === 0 && (
        <div className="empty-state">No coffees match that search.</div>
      )}

      {view === "cards" && (
        <div className="card-list" style={{ marginTop: 16 }}>
          {groupedCards.map((item, idx) =>
            item.type === "header" ? (
              <div
                key={`h-${item.roaster}-${idx}`}
                className="roaster-header"
                style={{
                  background: (roasterColors[item.roaster] || COLOR_POOL[0]).chip,
                  color: (roasterColors[item.roaster] || COLOR_POOL[0]).text,
                }}
              >
                {item.roaster}
              </div>
            ) : (
              <div key={item.coffee.id} id={`coffee-card-${item.coffee.id}`} className="coffee-card">
                <div className="card-top">
                  <RoasterSelect
                    value={item.coffee.roaster}
                    colors={colorsFor(item.coffee)}
                    roasters={roasters}
                    onChange={(val) => updateRoaster(item.coffee.id, val)}
                  />
                  <div className="card-actions">
                    <button className="icon-btn" title="Copy all recipes" onClick={() => setCopyPayload({ type: "coffee", coffee: item.coffee })}>⎘</button>
                    <button
                      className="icon-btn danger"
                      title="Delete coffee"
                      onClick={() => setConfirmDeleteId(item.coffee.id)}
                    >
                      ✕
                    </button>
                  </div>
                </div>

                <div className="field-name">
                  <EditableCell value={item.coffee.name} onChange={(v) => updateCoffeeField(item.coffee.id, "name", v)} />
                </div>
                <div className="field-origin">
                  <EditableCell value={item.coffee.origin} onChange={(v) => updateCoffeeField(item.coffee.id, "origin", v)} />
                </div>

                <div className="field-row">
                  <div>
                    <div className="field-label">Process</div>
                    <EditableCell value={item.coffee.process} onChange={(v) => updateCoffeeField(item.coffee.id, "process", v)} />
                  </div>
                  <div>
                    <div className="field-label">Variety</div>
                    <EditableCell value={item.coffee.variety} onChange={(v) => updateCoffeeField(item.coffee.id, "variety", v)} />
                  </div>
                </div>

                <div>
                  <div className="field-label">Notes</div>
                  <EditableCell
                    value={item.coffee.notes}
                    multiline
                    onChange={(v) => updateCoffeeField(item.coffee.id, "notes", v)}
                  />
                </div>

                <div className="recipes-section">
                  <div className="recipes-heading">Recipes by grinder</div>
                  {item.coffee.recipes.map((recipe) => (
                    <div key={recipe.id} className="recipe-block">
                      <div className="recipe-block-top">
                        <div className="recipe-grinder-name">
                          <EditableCell
                            value={recipe.grinder}
                            onChange={(v) => updateRecipe(item.coffee.id, recipe.id, "grinder", v)}
                          />
                        </div>
                        <select
                          className="grinder-type-select"
                          value={recipe.grinderType}
                          onChange={(e) => updateRecipe(item.coffee.id, recipe.id, "grinderType", e.target.value)}
                        >
                          <option value="Original">Original</option>
                          <option value="Upgrade">Upgrade</option>
                        </select>
                        <div className="recipe-actions">
                          <button className="icon-btn" title="Copy this recipe" onClick={() => setCopyPayload({ type: "recipe", coffee: item.coffee, recipe })}>⎘</button>
                          <button className="icon-btn danger" title="Remove recipe" onClick={() => requestDeleteRecipe(item.coffee, recipe.id)}>✕</button>
                        </div>
                      </div>

                      {recipe.grinderType === "Upgrade" && (
                        <div className="upgrade-note">
                          <div className="field-label">Upgraded with</div>
                          <EditableCell
                            value={recipe.grinderUpgrade}
                            onChange={(v) => updateRecipe(item.coffee.id, recipe.id, "grinderUpgrade", v)}
                          />
                        </div>
                      )}

                      <div className="recipe-grid">
                        <div>
                          <div className="field-label">Machine</div>
                          <EditableCell value={recipe.machine} onChange={(v) => updateRecipe(item.coffee.id, recipe.id, "machine", v)} />
                        </div>
                        <div>
                          <div className="field-label">Dose (g)</div>
                          <EditableCell value={recipe.dose} onChange={(v) => updateRecipe(item.coffee.id, recipe.id, "dose", v)} />
                        </div>
                        <div>
                          <div className="field-label">Yield (ml)</div>
                          <EditableCell value={recipe.yieldMl} onChange={(v) => updateRecipe(item.coffee.id, recipe.id, "yieldMl", v)} />
                        </div>
                        <div>
                          <div className="field-label">Time (s)</div>
                          <EditableCell value={recipe.time} onChange={(v) => updateRecipe(item.coffee.id, recipe.id, "time", v)} />
                        </div>
                        <div>
                          <div className="field-label">Grind</div>
                          <EditableCell value={recipe.grindSetting} onChange={(v) => updateRecipe(item.coffee.id, recipe.id, "grindSetting", v)} />
                        </div>
                        <div>
                          <div className="field-label">Roast</div>
                          <EditableCell value={recipe.roast} onChange={(v) => updateRecipe(item.coffee.id, recipe.id, "roast", v)} />
                        </div>
                      </div>

                      {confirmDeleteRecipe && confirmDeleteRecipe.coffeeId === item.coffee.id && confirmDeleteRecipe.recipeId === recipe.id && (
                        <div className="confirm-bar">
                          <span>Remove this grinder's recipe?</span>
                          <button className="btn danger" onClick={() => doDeleteRecipe(item.coffee.id, recipe.id)}>Remove</button>
                          <button className="btn ghost" onClick={() => setConfirmDeleteRecipe(null)}>Cancel</button>
                        </div>
                      )}
                    </div>
                  ))}
                  <button className="btn ghost add-recipe-btn" onClick={() => addRecipe(item.coffee.id)}>+ Recipe for another grinder</button>
                </div>

                {confirmDeleteId === item.coffee.id && (
                  <div className="confirm-bar">
                    <span>
                      {item.coffee.recipes.length <= 1
                        ? `Delete "${item.coffee.name}"? It only has one recipe, so this removes the whole coffee.`
                        : `Delete "${item.coffee.name}" and all ${item.coffee.recipes.length} of its recipes?`}
                    </span>
                    <button className="btn danger" onClick={() => doDelete(item.coffee.id)}>Delete</button>
                    <button className="btn ghost" onClick={() => setConfirmDeleteId(null)}>Cancel</button>
                  </div>
                )}
              </div>
            )
          )}
        </div>
      )}

      {view === "table" && tableRows.length > 0 && (
        <div className="table-wrap">
          <table className="data-table">
            <thead>
              <tr>
                <th>Roaster</th>
                <th>Coffee</th>
                <th>Origin</th>
                <th>Process</th>
                <th>Variety</th>
                <th>Grinder</th>
                <th>Type</th>
                <th>Upgrade detail</th>
                <th>Machine</th>
                <th>Dose</th>
                <th>Yield</th>
                <th>Time</th>
                <th>Grind</th>
                <th>Roast</th>
                <th>Notes</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {tableRows.map(({ coffee, recipe }) => {
                const isLastRecipe = coffee.recipes.length <= 1;
                const confirmingThis =
                  (isLastRecipe && confirmDeleteId === coffee.id) ||
                  (!isLastRecipe && confirmDeleteRecipe && confirmDeleteRecipe.coffeeId === coffee.id && confirmDeleteRecipe.recipeId === recipe.id);
                return (
                  <tr key={recipe.id}>
                    <td style={{ minWidth: 150 }}>
                      <RoasterSelect
                        value={coffee.roaster}
                        colors={colorsFor(coffee)}
                        roasters={roasters}
                        onChange={(val) => updateRoaster(coffee.id, val)}
                      />
                    </td>
                    <td style={{ minWidth: 150 }}>
                      <EditableCell value={coffee.name} onChange={(v) => updateCoffeeField(coffee.id, "name", v)} />
                    </td>
                    <td style={{ minWidth: 190 }}>
                      <EditableCell value={coffee.origin} onChange={(v) => updateCoffeeField(coffee.id, "origin", v)} />
                    </td>
                    <td style={{ minWidth: 110 }}>
                      <EditableCell value={coffee.process} onChange={(v) => updateCoffeeField(coffee.id, "process", v)} />
                    </td>
                    <td style={{ minWidth: 130 }}>
                      <EditableCell value={coffee.variety} onChange={(v) => updateCoffeeField(coffee.id, "variety", v)} />
                    </td>
                    <td style={{ minWidth: 130 }}>
                      <EditableCell value={recipe.grinder} onChange={(v) => updateRecipe(coffee.id, recipe.id, "grinder", v)} />
                    </td>
                    <td style={{ width: 100 }}>
                      <select
                        className="grinder-type-select"
                        value={recipe.grinderType}
                        onChange={(e) => updateRecipe(coffee.id, recipe.id, "grinderType", e.target.value)}
                      >
                        <option value="Original">Original</option>
                        <option value="Upgrade">Upgrade</option>
                      </select>
                    </td>
                    <td style={{ minWidth: 140 }}>
                      {recipe.grinderType === "Upgrade" ? (
                        <EditableCell value={recipe.grinderUpgrade} onChange={(v) => updateRecipe(coffee.id, recipe.id, "grinderUpgrade", v)} />
                      ) : (
                        <span className="cell-placeholder">—</span>
                      )}
                    </td>
                    <td style={{ minWidth: 110 }}>
                      <EditableCell value={recipe.machine} onChange={(v) => updateRecipe(coffee.id, recipe.id, "machine", v)} />
                    </td>
                    <td style={{ width: 60 }}>
                      <EditableCell value={recipe.dose} onChange={(v) => updateRecipe(coffee.id, recipe.id, "dose", v)} />
                    </td>
                    <td style={{ width: 60 }}>
                      <EditableCell value={recipe.yieldMl} onChange={(v) => updateRecipe(coffee.id, recipe.id, "yieldMl", v)} />
                    </td>
                    <td style={{ width: 60 }}>
                      <EditableCell value={recipe.time} onChange={(v) => updateRecipe(coffee.id, recipe.id, "time", v)} />
                    </td>
                    <td style={{ width: 100 }}>
                      <EditableCell value={recipe.grindSetting} onChange={(v) => updateRecipe(coffee.id, recipe.id, "grindSetting", v)} />
                    </td>
                    <td style={{ width: 100 }}>
                      <EditableCell value={recipe.roast} onChange={(v) => updateRecipe(coffee.id, recipe.id, "roast", v)} />
                    </td>
                    <td style={{ minWidth: 200 }}>
                      <EditableCell value={coffee.notes} multiline onChange={(v) => updateCoffeeField(coffee.id, "notes", v)} />
                    </td>
                    <td style={{ minWidth: 150 }}>
                      {confirmingThis ? (
                        <div className="row-actions">
                          <button
                            className="btn danger"
                            onClick={() => (isLastRecipe ? doDelete(coffee.id) : doDeleteRecipe(coffee.id, recipe.id))}
                          >
                            Del
                          </button>
                          <button
                            className="btn ghost"
                            onClick={() => { setConfirmDeleteId(null); setConfirmDeleteRecipe(null); }}
                          >
                            X
                          </button>
                        </div>
                      ) : (
                        <div className="row-actions">
                          <button className="icon-btn" title="Copy this recipe" onClick={() => setCopyPayload({ type: "recipe", coffee, recipe })}>⎘</button>
                          <button className="icon-btn" title="Add recipe for another grinder" onClick={() => addRecipe(coffee.id)}>+</button>
                          <button className="icon-btn danger" title="Remove recipe" onClick={() => requestDeleteRecipe(coffee, recipe.id)}>✕</button>
                        </div>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}

      {addRoasterOpen && (
        <AddRoasterModal
          onConfirm={confirmAddRoaster}
          onClose={() => {
            setAddRoasterOpen(false);
            setPendingRoasterRowId(null);
          }}
        />
      )}

      {addCoffeeOpen && (
        <AddCoffeeModal
          roasters={roasters}
          defaultRoaster={filter !== "All" ? filter : roasters[0]}
          onConfirm={addCoffee}
          onClose={() => setAddCoffeeOpen(false)}
        />
      )}

      {manageRoastersOpen && (
        <ManageRoastersModal
          roasters={roasters}
          rows={coffees}
          colors={roasterColors}
          onDelete={deleteRoaster}
          onAdd={addRoasterFromManager}
          onRename={renameRoaster}
          onClose={() => setManageRoastersOpen(false)}
        />
      )}

      {copyPayload && (
        <CopyRecipeModal text={copyText} onClose={() => setCopyPayload(null)} />
      )}

      {importPreview && (
        <ImportModal
          preview={importPreview}
          onReplace={applyImportReplace}
          onMerge={applyImportMerge}
          onClose={() => setImportPreview(null)}
        />
      )}
    </div>
  );
}
