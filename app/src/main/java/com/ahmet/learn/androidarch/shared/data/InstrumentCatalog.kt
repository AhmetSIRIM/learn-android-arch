package com.ahmet.learn.androidarch.shared.data

import com.ahmet.learn.androidarch.shared.domain.CatalogItem
import com.ahmet.learn.androidarch.shared.domain.CatalogItemId

/**
 * The static catalog behind the fake. Deliberately NOT alphabetical: the
 * ordering rule lives in SearchCatalogUseCase, and pre-sorted source data
 * would let an ordering bug pass every test.
 */
object InstrumentCatalog {

    val items: List<CatalogItem> = listOf(
        instrument("piano", "Piano", "Keyboards", "Hammers striking strings, controlled from a keyboard of 88 keys."),
        instrument("violin", "Violin", "Strings", "The soprano voice of the string family, played with a bow."),
        instrument("trumpet", "Trumpet", "Brass", "Bright, agile brass instrument with three valves."),
        instrument("drums", "Drum Kit", "Percussion", "A collection of drums and cymbals played by one seated player."),
        instrument("guitar", "Guitar", "Strings", "Six strings, fretted neck; plucked or strummed."),
        instrument("cello", "Cello", "Strings", "Tenor-to-bass string instrument held between the knees."),
        instrument("flute", "Flute", "Woodwinds", "Side-blown woodwind producing sound from air across an opening."),
        instrument("clarinet", "Clarinet", "Woodwinds", "Single-reed woodwind with a wide expressive range."),
        instrument("oboe", "Oboe", "Woodwinds", "Double-reed woodwind that traditionally gives the orchestra its tuning A."),
        instrument("bassoon", "Bassoon", "Woodwinds", "The bass voice of the double-reed family."),
        instrument("saxophone", "Saxophone", "Woodwinds", "Single-reed instrument in brass body, the jazz signature sound."),
        instrument("trombone", "Trombone", "Brass", "Brass instrument pitched by a hand-operated slide."),
        instrument("french-horn", "French Horn", "Brass", "Coiled brass instrument with a warm, round tone."),
        instrument("tuba", "Tuba", "Brass", "The largest and lowest of the standard brass instruments."),
        instrument("timpani", "Timpani", "Percussion", "Tuned kettledrums played with felt-headed mallets."),
        instrument("xylophone", "Xylophone", "Percussion", "Wooden bars struck with mallets, bright and percussive."),
        instrument("marimba", "Marimba", "Percussion", "Deeper, resonant cousin of the xylophone with tube resonators."),
        instrument("harp", "Harp", "Strings", "Forty-seven strings plucked directly, pedals altering pitch."),
        instrument("double-bass", "Double Bass", "Strings", "The lowest-pitched bowed string instrument."),
        instrument("banjo", "Banjo", "Strings", "Plucked string instrument with a drum-like resonating body."),
        instrument("mandolin", "Mandolin", "Strings", "Small plucked instrument with four double courses of strings."),
        instrument("ukulele", "Ukulele", "Strings", "Four-string Hawaiian instrument of the guitar family."),
        instrument("harpsichord", "Harpsichord", "Keyboards", "Keyboard instrument whose strings are plucked, not struck."),
        instrument("organ", "Organ", "Keyboards", "Wind-driven pipes controlled from keyboards and pedals."),
        instrument("accordion", "Accordion", "Keyboards", "Bellows-driven free-reed instrument worn on the chest."),
        instrument("recorder", "Recorder", "Woodwinds", "End-blown duct flute, the classroom classic with a long court history."),
    )

    private fun instrument(id: String, name: String, family: String, description: String) =
        CatalogItem(
            id = CatalogItemId(id),
            name = name,
            family = family,
            description = description,
        )
}
