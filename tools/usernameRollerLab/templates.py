"""Templates: each slot is a literal word or a list of dictionary names, whose union it draws from."""

ADJECTIVES = ["moods", "glow", "tastes", "sizes", "colors"]
NOUNS = ["critters", "eats", "sky", "street", "tunes"]
THINGS = ["eats", "sky", "street", "tunes"]
FLOCKS = ["critterFlocks", "skyFlocks", "eatsHeaps"]

TEMPLATES = {
    "adjectiveNoun": [ADJECTIVES, NOUNS],                               # NeonPigeon
    "theAdjectiveNoun": ["The", ADJECTIVES, NOUNS],                     # TheSlyRaccoon
    "thingCritter": [THINGS, ["critters"]],                             # CurbCrow
    "roleOfThePlace": [["roles"], "Of", "The", ["places"]],             # MayorOfTheStoop
    "verbTheNoun": [["verbs"], "The", NOUNS + FLOCKS],                  # ChaseTheMoon, FeedTheCrows
    "thingRole": [THINGS, ["roles"]],                                   # TacoBaron
    "nounAndNoun": [NOUNS, "And", NOUNS],                               # BanjoAndOwl
    "verbTheAdjectiveNoun": [["verbs"], "The", ADJECTIVES, NOUNS + FLOCKS],  # ChaseTheNeonMoon
}

# denser templates, held back until the drawn ones run short of free names
RESERVE_TEMPLATES = {
    "adjectiveThingCritter": [ADJECTIVES, THINGS, ["critters"]],        # NeonCurbCrow
    "adjectiveThingRole": [ADJECTIVES, THINGS, ["roles"]],              # FuzzyTacoBaron
    "adjectiveCritterRole": [ADJECTIVES, ["critters"], ["roles"]],      # SlyOwlWizard
    "adjectiveRoleOfPlace": [ADJECTIVES, ["roles"], "Of", ["places"]],  # SlyMayorOfDocks
}

MAX_LENGTH = 16
