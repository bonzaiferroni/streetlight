"""Themed word lists, each one part of speech, in the spirit of the street."""

DICTIONARIES = {
    # adjectives
    "moods": """Sly Shy Bold Brave Merry Jolly Lucky Sleepy Plucky Dapper Grumpy Snappy Hungry Curious
        Witty Sunny Cheery Gentle Fierce Sneaky Rowdy Zany Giddy Peppy Moody Breezy Chill Cozy Feisty
        Quirky Wily Nimble Noble Proud Humble Quiet Loud Odd Wild Calm Keen Cool Swift Lazy Busy Fancy
        Funky Jazzy Groovy Spry
        Snazzy Spiffy Nifty Dandy Dizzy Fuzzy Fluffy Scrappy Swanky Sassy Bouncy Jumpy Perky Wiggly
        Spooky Mellow""",
    "glow": """Neon Dim Bright Starry Moonlit Dusky Golden Silver Shiny Glossy Misty Foggy Rainy Stormy
        Frosty Amber Cosmic Lunar Solar Velvet Twilit Hazy Glowy Sparky""",
    "tastes": """Spicy Salty Sweet Saucy Toasty Fizzy Sticky Zesty Crispy Cheesy Crunchy Buttery Sugary
        Smoky Tangy Minty Peachy Juicy Greasy Sour""",
    "sizes": "Wee Tiny Little Big Grand Mighty Giant Mini Jumbo Teeny",
    "colors": "Red Blue Green Pink Teal Rusty Coral Indigo Violet Scarlet",

    # nouns
    "critters": """Cat Crow Fox Rat Owl Moth Bat Toad Gull Mutt Hound Pigeon Possum Sparrow Cricket Beetle
        Raccoon Mouse Dog Pup Kitten Ferret Badger Otter Skunk Squirrel Hare Frog Snail Wasp Bee Ant
        Lizard Gecko Newt Magpie Raven Robin Wren Finch Duck Goose Swan Heron Bear Wolf Coyote Weasel
        Mole Eel Crab Pug Hen Cub Yak Emu Elk Koi Gnat Slug Lark Boa""",
    "eats": """Taco Bao Gyro Bagel Churro Donut Crepe Kebab Nacho Waffle Noodle Pickle Pretzel Tamale Samosa
        Biscuit Burrito Pizza Slice Hotdog Burger Falafel Dumpling Ramen Curry Sushi Mochi Muffin Cookie
        Fudge Toffee Popcorn Corndog Arepa Pierogi Satay Pho Boba Latte Cocoa Soda Lemon Mango Peach
        Cherry Bun Toast Gravy Salsa Nugget Kimchi""",
    "sky": """Moon Star Sun Comet Nova Orbit Meteor Planet Dusk Dawn Aurora Nebula Galaxy Cosmos Quasar
        Pulsar Eclipse Zenith Halo Cloud Rainbow Sky Mars Venus Saturn Pluto Luna Rocket Night""",
    "street": """Lamp Curb Bench Sign Alley Stoop Kiosk Mural Awning Gutter Bridge Tram Bus Hydrant Lantern
        Corner Block Plaza Market Avenue Dock Rooftop Taxi Cab Subway Metro Bike Scooter Puddle Brick
        Cobble Fence Gate Arch Fountain Statue Meter Booth Cart Stall Siren Poster Sticker Manhole
        Drain Pole Tower Window Ladder""",
    "tunes": """Banjo Fiddle Drum Kazoo Horn Tuba Bongo Riff Jig Chord Ballad Cymbal Guitar Piano Flute Harp
        Lute Sax Cello Oboe Bass Bell Whistle Organ Ukulele Trumpet Song Tune Beat Groove Rhythm Melody
        Encore Chorus Verse Tempo Echo Vinyl Record Mixtape""",
    "roles": """Mayor Keeper Piper Poet Busker Vendor Drifter Juggler Ranger Captain Baron Bandit Wizard
        Rogue Knight Pirate Sheriff Duke Queen King Prince Chef Judge Hermit Monk Sage Scout Pilot Rider
        Dancer Singer Painter Prophet Ghost Goblin Gremlin Rascal Scamp Champ Boss Chief Hero Maestro
        Mystic Oracle Nomad""",
    "places": """Stoop Curb Alley Corner Block Plaza Market Avenue Docks Rooftop Street Square Bridge Park
        Pier Station Subway Gutter Fountain Diner Arcade Bazaar Lane Road Harbor Garden Night Moon Stars
        Sky""",
    "critterFlocks": """Crows Cats Foxes Rats Owls Moths Bats Toads Gulls Pigeons Possums Sparrows Crickets
        Beetles Raccoons Mice Dogs Pups Frogs Snails Bees Ants Ravens Ducks Geese Wolves""",
    "skyFlocks": "Stars Comets Planets Clouds Meteors Moons",
    "eatsHeaps": "Tacos Donuts Churros Pickles Noodles Waffles Pretzels Nachos Fries Bagels Dumplings",

    # verbs
    "verbs": """Chase Mind Feed Ride Catch Count Hum Roam Follow Find Hunt Ask Fear Love Hug Greet Wake
        Join Chart Paint Toast Free Watch Seek Meet Beat Jam Rock""",
}

DICTIONARIES = {name: words.split() for name, words in DICTIONARIES.items()}
