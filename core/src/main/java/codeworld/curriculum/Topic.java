package codeworld.curriculum;

import static codeworld.curriculum.Sector.ARCHIVE;
import static codeworld.curriculum.Sector.DISPATCH;
import static codeworld.curriculum.Sector.DRAFTING_OFFICE;
import static codeworld.curriculum.Sector.FOREST;
import static codeworld.curriculum.Sector.POST_OFFICE;
import static codeworld.curriculum.Sector.RAIL_YARD;
import static codeworld.curriculum.Sector.SIGNAL_TOWER;
import static codeworld.curriculum.Sector.VAULT;
import static codeworld.curriculum.Sector.WAREHOUSE;

/** The 47 curriculum topics; {@code huTitle} matches the traceability matrix (spec chapter 2) letter by letter. */
public enum Topic {
    T01("Algoritmusok hatékonysága", RAIL_YARD, 2),
    T02("Aszimptotikus függvényosztályok", RAIL_YARD, 2),
    T03("Beszúró rendezés", RAIL_YARD, 1),
    T04("Összefésülő rendezés", RAIL_YARD, 2),
    T05("Kupacrendezés", RAIL_YARD, 2),
    T06("Gyorsrendezés", RAIL_YARD, 2),
    T07("Leszámláló rendezés", RAIL_YARD, 2),
    T08("Számjegyes rendezés", RAIL_YARD, 2),
    T09("Edényrendezés", RAIL_YARD, 2),
    T10("Elsőbbségi sorok megvalósítása kupacokkal", DISPATCH, 3),
    T11("Mediánok és rendezett minták", DISPATCH, 3),
    T12("Kiválasztás átlagosan lineáris időben", DISPATCH, 3),
    T13("Dinamikus halmazok", WAREHOUSE, 4),
    T14("Vermek és sorok megvalósítása tömbökkel", WAREHOUSE, 4),
    T15("Láncolt listák", WAREHOUSE, 4),
    T16("Mutatók és objektumok ábrázolása tömbökkel", WAREHOUSE, 4),
    T17("Gyökeres fák ábrázolása", WAREHOUSE, 4),
    T18("Közvetlen címzésű táblázatok", POST_OFFICE, 4),
    T19("Hasító táblázatok, ütközés feloldása láncolással", POST_OFFICE, 4),
    T20("Hasító függvények", POST_OFFICE, 4),
    T21("Nyílt címzés: lineáris és négyzetes kipróbálás", POST_OFFICE, 4),
    T22("Dupla hasítás", POST_OFFICE, 4),
    T23("Bináris keresőfák: fabejárás", FOREST, 5),
    T24("Adott kulcsú elem, maximum és minimum keresése", FOREST, 5),
    T25("Megelőző és rákövetkező meghatározása", FOREST, 5),
    T26("Beszúrás és törlés bináris keresőfában", FOREST, 5),
    T27("Piros-fekete fák: forgatások", FOREST, 5),
    T28("Piros-fekete fák: beszúrás", FOREST, 5),
    T29("Adatszerkezetek kibővítése: rendezett-minta-fák", FOREST, 5),
    T30("Intervallum-fák", FOREST, 5),
    T31("B-fák: létrehozás, keresés", ARCHIVE, 6),
    T32("B-fák: csúcs szétvágása, kulcs beszúrása", ARCHIVE, 6),
    T33("Dinamikus programozás", DRAFTING_OFFICE, 6),
    T34("Mátrixok véges sorozatainak szorzása", DRAFTING_OFFICE, 6),
    T35("Leghosszabb közös részsorozat", DRAFTING_OFFICE, 6),
    T36("Mohó algoritmusok", DRAFTING_OFFICE, 7),
    T37("Az esemény kiválasztási probléma", DRAFTING_OFFICE, 7),
    T38("A Huffman-kód", DRAFTING_OFFICE, 7),
    T39("Közelítő algoritmusok", DRAFTING_OFFICE, 7),
    T40("A mohó halmazlefogási algoritmus", DRAFTING_OFFICE, 7),
    T41("A mintaillesztési probléma, egyszerű mintaillesztés", SIGNAL_TOWER, 7),
    T42("A Rabin-Karp algoritmus", SIGNAL_TOWER, 7),
    T43("Mintaillesztés véges automatákkal", SIGNAL_TOWER, 7),
    T44("A Knuth-Morris-Pratt algoritmus", SIGNAL_TOWER, 7),
    T45("Titkosítás, digitális aláírás", VAULT, 8),
    T46("A Rivest-Shamir-Adleman nyilvános kulcsú titkosírás", VAULT, 8),
    T47("Az RSA számelméleti alapjai", VAULT, 8);

    private final String huTitle;
    private final Sector sector;
    private final int plannedSprint;

    Topic(String huTitle, Sector sector, int plannedSprint) {
        this.huTitle = huTitle;
        this.sector = sector;
        this.plannedSprint = plannedSprint;
    }

    public String huTitle() {
        return huTitle;
    }

    public Sector sector() {
        return sector;
    }

    public int plannedSprint() {
        return plannedSprint;
    }
}
