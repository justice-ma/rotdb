package com.rotdb.shared.combat.domain.model.enums;

public enum BuffId {
    ENCHANTMENTOFSAVAGERY(0, 0, false, "Savagery"),
    ENCHANTMENTOFAGONY(0, 0, false, "Agony"),
    ENCHANTMENTOFHEROISM(0, 0, false, "Heroism"),
    ENCHANTMENTOFDISPELLING(0, 0, false, "Dispelling"),
    ENCHANTMENTOFDREAD(0, 0, false, "Dread"),
    ENCHANTMENTOFSHADOWS(0, 0, false, "Shadows"),
    ENCHANTMENTOFAFFLICTION(0, 0, false, "Affliction"),
    ENCHANTMENTOFFLAMES(0, 0, false, "Flames"),
    ENCHANTMENTOFMETAPHYSICS(0, 0, false, "Metaphysics"),
    SHARDOFGENESIS(0, 0, false, "Shard of Genesis"),
    DRACONICFRUIT(0, 0, false, "Draconic Fruit"),
    SMASH(0, 0, false, "Rend"),
    CHAOSROAR(0, 0, false, "Chaos Roar"),
    SUNSHINE(0, 0, false, "Sunshine"),
    DEATHSWIFTNESS(0, 0, false, "Death Swiftness"),
    BERSERK(0, 0, false, "Berserk"),
    ZGS(0, 0, false, "Zaros Godsword"),
    UNDEADSLAYERSIGIL(0, 0, false, "Undead Slayer Sigil"),
    DRAGONSLAYERSIGIL(0, 0, false, "Dragon Slayer Sigil"),
    DEMONSLAYERSIGIL(0, 0, false, "Demon Slayer Sigil"),
    VAMPYRESLAYERSIGIL(0, 0, false, "Vampyre Slayer"),
    REAPERSCREW(0, 0, false, "Reapers Crew"),
    RUNICCHARGE(0, 0, false, "Runic Charge"),
    KALG(0, 0, false, "Kal'gerion Scroll"),
    ECLIPSEDSOUL(0, 0, false, "Eclipsed Soul"),
    SPLITSOUL(0, 0, false, "Split Soul"),
    INSTABILITY(0, 0, false, "Instability"),
    BALANCEBYFORCE(0, 0, false, "Balance by Force"),
    DBA(0, 0, false, "Dragon Battleaxe"),
    DRAGONSCIMITAR(0, 0, false, "Dragon Scimitar"),
    GALES(0, 0, false, "Galeshot"),
    FURYBUFF(0, 0, false, "Fury"),
    GREATERFURYBUFF(0, 0, false, "Greater Fury"),
    CONCENTRATEDBLASTBUFF(0, 0, false, "Concentrated Blast"),
    GREATERCONCENTRATEDBLASTBUFF(0, 0, false, "Greater Concentrated Blast"),
    RAPIDFIREBUFF(0, 0, false, "Rapidfire"),
    ASPHYXIATEBUFF(0, 0, false, "Channelled Might"),
    FROSTBLADES(0, 0, false, "Frostblades"),
    BLOODLUST(0, 0, false, "Bloodlust"),
    CONFLAGRATE(0, 0, false, "Conflagrate"),
    BLASTINFUSED(0, 0, false, "Blast Infused"),
    PUNCTURED(0, 250, true, "Punctured (Splintering Arrows)"),
    STONEOFJAS(0, 6, true, "Stone of Jas"),
    RUBYAURORA(0, 3, true, "Ruby Aurora"),
    GRAVITATE(0, 20, true, "Gravitate"),
    WENSTACKS(0, 10, true, "Wen Stacks"),
    REVENGESTACKS(0, 20, true, "Revenge Stacks"),
    RUTHLESSSTACKS(0, 5, true, "Ruthless Stacks"),
    GUARDHOUSE(0, 3, true, "Guardhouse Tier"),
    TITHESTACKS(0, 12, true, "Tithe Stacks"),
    PUZZLEBOX(0, 6, true, "Puzzlebox"),
    NOPENOPENOPE(0, 2, true, "Nope Nope Nope"),
    BALANCEOFPOWER(0, 6, true, "Balance of Power"),
    TELOSREDSTREAM(0, 0, false, "Telos: You in Red Stream"),
    TELOSBLACKSTREAM(0, 0, false, "Telos: You in Black Stream"),
    TELOSINBLACKSTREAM(0, 0, false, "Telos: Boss in Black Stream"),
    GUARDIANSTRIUMPH(0, 6, true, "Guardians Triumph"),
    SLAYERLODGE(0, 3, true, "Slayer Lodge"),
    ESSENCECORRUPTIONSTACKS(0, 100, true, "Essence Corruption"),
    NOFEAR(0, 2, true, "No Fear"),
    PERFECTEQUILIBRIUMSTACKS(0, 7, true, "Perfect Equilibrium"),
    /** Not a buff in the game: starts each ability at the stacks whose procs deal the most damage. */
    OPTIMALPERFECTEQUILIBRIUM(0, 0, false, "Optimal Perfect Equilibrium"),
    PRIMORDIALICESTACKS(0, 10, true, "Primordial Ice"),
    TIMESINCELASTATTACK(0, 10, true, "Time Since Last Attack"),
    REAPERSTACKS(0, 30, true, "Reaper Stacks"),
    BLEEDS(0, 4, true, "Bleeds on Target"),
    BLACKSTONEARROWSTACKS(0, 21, true, "BSA Stacks"),
    LORDOFBONESSTACKS(0, 200, true, "LoB Stacks"),
    COMBUSTED(0, 0, false, "Combusted"),
    FLAMEBOUNDRIVAL(0, 0, false, "Flamebound Rival"),
    HAUNTED(0, 0, false, "Haunted"),
    VULNED(0, 0, false, "Vulned"),
    CURSED(0, 0, false, "Cursed"),
    SMOKECLOUDED(0, 0, false, "Smoke Clouded"),
    OBLITERATED(0, 0, false, "Statius' Warhammer"),
    BANDOSBOOK(0, 0, false, "Bandos Book"),
    CLAWSOFGUTHIX(0, 0, false, "Claws of Guthix"),
    CLOBBER(0, 0, false, "Clobber"),
    SUNDER(0, 0, false, "Sunder"),
    BACKSTAB(0, 0, false, "Backstab"),
    CROESUSSPORED(0, 0, false, "Croesus Spored"),
    BERSERKERSFURY(0, 0, false, "Berserker's Fury"),
    LIVINGDEATH(0, 0, false, "Living Death"),
    BOOKUPTIME(0, 100, true, "Book Uptime"),
    BOLTPROCCHANCE(0, 100, true, "Bolt Proc Chance"),
    /** Turns off every bolt effect, the armour sets' included, so the site can show what they add. */
    NOBOLTPROCS(0, 0, false, "No Bolt Procs"),
    GEMSTONEDRAGONSTONE(0, 0, false, "Gemstone Armour (Dragonstone)"),
    GEMSTONEONYX(0, 0, false, "Gemstone Armour (Onyx)"),
    RANGEDCAPE(0, 0, false, "Ranged Cape"),
    ELITESEERSVILLAGE(0, 0, false, "Elite Seers' Village"),
    SLAYERHELM(0, 6, true, "Slayer Helmet"),
    DEATHSPARK(0, 5, true, "Death Spark"),
    SOULSTACKS(0, 5, true, "Soul Stacks"),
    NECROSIS(0, 12, true, "Necrosis"),
    RAGE(0, 25, true, "Rage Stacks"),
    VALOUR(0, 25, true, "Valour Stacks"),
    STRENGTHCAPE(0, 0, false, "Strength Cape"),
    HEIGHTENEDSENSES(0, 0, false, "Heightened Senses"),
    METEORSTRIKE(0, 0, false, "Meteor Strike"),
    ADRENALINEPOTION(0, 0, false, "Adrenaline Potion"),
    SUPERADRENALINEPOTION(0, 0, false, "Super Adrenaline Potion"),
    ADRENALINERENEWAL(0, 0, false, "Adrenaline Renewal"),
    VESTMENTSBLEED(0, 0, false, "Vestments Adrenaline Refund"),
    ASYLUMSURGEONSRINGPROC(0, 0, false, "Asylum Surgeon's Ring Proc"),
    RINGOFDEATHPROC(0, 0, false, "Ring of Death Proc"),
    IMPATIENTPROC(0, 0, false, "Impatient Proc"),
    IMBUESHADOWS(0, 0, false, "Imbue Shadows"),
    FURYOFTHESMALL(0, 0, false, "Fury of the Small"),
    NATURALINSTINCT(0, 0, false, "Natural Instinct"),
    RELENTLESSPROC(0, 0, false, "Relentless Proc"),
    CONSERVATIONOFENERGY(0, 0, false, "Conservation Of Energy"),
    RINGOFVIGOUR(0, 0, false, "Ring of Vigour"),
    KWUARM(0, 4, true, "Kwuarm Sticks"),
    BIK_ARROWS(0, 150, true, "Bik Arrows"),
    STRIKING_LIGHT(0, 0, false, "Striking Light", "blessings/Striking_Light.png"),
    TERAGARDS_AEGIS(0, 0, false, "Teragard's Aegis", "blessings/Teragard's_Aegis.png"),
    STEADFAST_WILL(0, 0, false, "Steadfast Will", "blessings/Steadfast_Will.png"),
    BIG_BONED(0, 0, false, "Big Boned", "blessings/Big_Boned.png"),
    BARKSCALES(0, 0, false, "Barkscales", "blessings/Barkscales.png"),
    SPLASH_ZONE(0, 0, false, "Splash Zone", "blessings/Splash_Zone.png"),
    ABYSSAL_CINDERS(0, 0, false, "Abyssal Cinders", "blessings/Abyssal_Cinders.png"),
    ADRENALINE_JUNKIE(0, 0, false, "Adrenaline Junkie", "blessings/Adrenaline_Junkie.png"),
    AVERNIC_RAMPAGE(0, 0, false, "Avernic Rampage", "blessings/Avernic_Rampage.png"),
    DEMONS_MARK(0, 0, false, "Demon's Mark", "blessings/Demon's_Mark.png"),
    ETERNAL_SUSTENANCE(0, 0, false, "Eternal Sustenance", "blessings/Eternal_Sustenance.png"),
    SACRED_FERVOR(0, 0, false, "Sacred Fervor", "blessings/Sacred_Fervor.png"),
    ICYENIC_FAITH(0, 0, false, "Icyenic Faith", "blessings/Icyenic_Faith.png"),
    NARAGI_EFFECT(0, 0, false, "Naragi Effect", "blessings/Naragi_Effect.png"),
    HAVOC_BORN(0, 0, false, "Havoc Born", "blessings/Havoc_Born.png"),
    TRUE_EQUILIBRIUM(0, 0, false, "True Equilibrium", "blessings/True_Equilibrium.png"),
    HIGHER_POWER(0, 0, false, "Higher Power", "blessings/Higher_Power.png"),
    UNHOLY_CRITUAL(0, 0, false, "Unholy Critual", "blessings/Unholy_Critual.png"),
    TEARING_THORNS(0, 0, false, "Tearing Thorns", "blessings/Tearing_Thorns.png"),
    LORD_OF_LIGHT(0, 0, false, "Lord of Light", "blessings/Lord_of_Light.png"),
    PERFIDIOUS(0, 0, false, "Perfidious", "blessings/Perfidious.png"),
    ENVENOMED(0, 0, false, "Envenomed", "blessings/Envenomed.png"),
    TEMPERED_HEART(0, 0, false, "Tempered Heart", "blessings/Tempered_Heart.png"),
    CHAOTIC_INSIGHT(0, 0, false, "Chaotic Insight", "blessings/Chaotic_Insight.png"),
    POWER_ARCHIVE(0, 0, false, "Power Archive", "blessings/Power_Archive.png"),
    GENESIS_ESSENCE(0, 0, false, "Genesis Essence", "blessings/Genesis_Essence.png"),
    INFERNAL_FIRE(0, 0, false, "Infernal Fire", "blessings/Infernal_Fire.png"),
    CRIMSON_SALVO(0, 0, false, "Crimson Salvo"),
    ARISEN_FLESH(0, 0, false, "Arisen Flesh");

    private final int minimumStacks, maximumStacks;
    private final boolean stackable;
    private final String label;
    private final String iconPath;

    BuffId(int minimumStacks, int maximumStacks, boolean stackable, String label) {
        this.minimumStacks = minimumStacks;
        this.maximumStacks = maximumStacks;
        this.stackable = stackable;
        this.label = label;
        this.iconPath = null;
    }

    BuffId(int minimumStacks, int maximumStacks, boolean stackable, String label, String iconPath) {
        this.minimumStacks = minimumStacks;
        this.maximumStacks = maximumStacks;
        this.stackable = stackable;
        this.label = label;
        this.iconPath = iconPath;
    }


    public int getMinimumStacks() {
        return minimumStacks;
    }

    public int getMaximumStacks() {
        return maximumStacks;
    }

    public boolean isStackable() {
        return stackable;
    }

    public String getLabel() {
        return label;
    }

    public String getIconPath() {
        return iconPath;
    }
}
