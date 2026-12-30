package com.gathin.tvhome

import java.io.File
import java.io.FileOutputStream
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy
import java.nio.charset.StandardCharsets
import java.util.ArrayList
import java.util.Arrays
import java.util.HashMap
import java.util.HashSet
import java.util.LinkedHashMap
import java.util.TreeMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.xmlpull.v1.XmlPullParser

/**
 * Plain JVM tests for the module card validators, the parser limits and the decision file format.
 */
public open class CardsTest {

    // ---- labels
    // ----------------------------------------------------------------------------------

    @Test
    public open fun labelAcceptsTheSpecAlphabet() {
        assertNull(Cards.checkLabel("Retro"))
        assertNull(Cards.checkLabel("NES & SNES games"))
        assertNull(Cards.checkLabel("Kid's TV+ 2.0-beta"))
        assertNull(Cards.checkLabel("123456789012345678901234"))
        // 24 characters
    }

    @Test
    public open fun labelRejectsLengthAndCharacters() {
        assertNotNull(Cards.checkLabel(null))
        assertNotNull(Cards.checkLabel(""))
        assertNotNull(Cards.checkLabel("1234567890123456789012345"))
        // 25
        assertNotNull(Cards.checkLabel("Netflіx"))
        // Cyrillic i look-alike
        assertNotNull(Cards.checkLabel("Retro\n"))
        assertNotNull(Cards.checkLabel("Retro\u0000"))
        assertNotNull(Cards.checkLabel("Retro\u202E"))
        // bidi override
        assertNotNull(Cards.checkLabel("Retro\u200D"))
        // zero width joiner
        assertNotNull(Cards.checkLabel("Retro!"))
        assertNotNull(Cards.checkLabel(" Retro"))
        assertNotNull(Cards.checkLabel("Retro "))
        assertNotNull(Cards.checkLabel("+.&"))
        // no letter or digit
        assertNotNull(Cards.checkLabel("@2131820545"))
        // a compiled @string reference
        assertNotNull(Cards.checkLabel("?2130968576"))
        // a compiled ?attr reference
    }

    @Test
    public open fun captionIsOptionalAndBounded() {
        assertNull(Cards.checkCaption(null))
        assertNull(Cards.checkCaption(""))
        assertNull(Cards.checkCaption("NES games"))
        assertNull(Cards.checkCaption("12345678901234567890123456789012"))
        // 32
        assertNotNull(Cards.checkCaption("123456789012345678901234567890123"))
        // 33
        assertNotNull(Cards.checkCaption("gamesé"))
        assertNotNull(Cards.checkCaption("NES\tgames"))
        assertNotNull(Cards.checkCaption("NES\u202Egames"))
        assertNotNull(Cards.checkCaption("@2131820545"))
    }

    @Test
    public open fun foldDropsCaseSpacesAndPunctuation() {
        assertEquals("retro", Cards.fold("Retro"))
        assertEquals("livetv", Cards.fold("Live TV"))
        assertEquals("tvvibehack", Cards.fold("tv-vibehack"))
        assertEquals("kidstv20", Cards.fold("Kid's TV+ 2.0"))
        assertEquals("", Cards.fold(null))
        assertEquals("netflx", Cards.fold("Netflіx"))
        // non ASCII letters never match anything
    }

    @Test
    public open fun reservedWordsAreSubstringsOrWholeNames() {
        val ui: MutableSet<String> = Cards.englishUiNames()
        assertTrue(Cards.isReserved(Cards.fold("Verified Retro"), ui))
        assertTrue(Cards.isReserved(Cards.fold("Retro (Official)"), ui))
        assertTrue(Cards.isReserved(Cards.fold("official"), ui))
        assertTrue(Cards.isReserved(Cards.fold("Settings"), ui))
        assertTrue(Cards.isReserved(Cards.fold("S E T T I N G S"), ui))
        assertTrue(Cards.isReserved(Cards.fold("Inputs"), ui))
        assertTrue(Cards.isReserved(Cards.fold("Live TV"), ui))
        assertTrue(Cards.isReserved(Cards.fold("Home"), ui))
        assertTrue(Cards.isReserved(Cards.fold("HDMI"), ui))
        assertTrue(Cards.isReserved(Cards.fold("HDMI 2"), ui))
        assertTrue(Cards.isReserved(Cards.fold("AV"), ui))
        assertTrue(Cards.isReserved(Cards.fold("tv-vibehack"), ui))
        assertFalse(Cards.isReserved(Cards.fold("Xbox"), ui))
        assertTrue(Cards.isReserved("", ui))
        assertFalse(Cards.isReserved(Cards.fold("Retro"), ui))
        assertFalse(Cards.isReserved(Cards.fold("Retro Settings Panel"), ui))
        // equality, not substring
    }

    @Test
    public open fun translatedUiNamesCountToo() {
        val ui: MutableSet<String> =
            HashSet(Arrays.asList(Cards.fold("Einstellungen"), Cards.fold("Eingänge")))
        assertTrue(Cards.isReserved(Cards.fold("Einstellungen"), ui))
        assertFalse(Cards.isReserved(Cards.fold("Settings panel"), ui))
    }

    @Test
    public open fun labelTakenByAnotherPackageOnly() {
        val names: MutableMap<String, MutableSet<String>> = HashMap()
        names.put("retro", HashSet(Arrays.asList("io.github.udhaykumarbala.retro")))
        names.put("netflix", HashSet(Arrays.asList("com.netflix.ninja")))
        assertFalse(Cards.isTaken("retro", "io.github.udhaykumarbala.retro", names))
        // its own app label
        assertTrue(Cards.isTaken("retro", "io.example.spoof", names))
        assertTrue(Cards.isTaken("netflix", "io.example.spoof", names))
        assertFalse(Cards.isTaken("retrogames", "io.example.spoof", names))
    }

    // ---- accent and digests
    // ----------------------------------------------------------------------

    @Test
    public open fun accentAcceptsWrittenAndCompiledForms() {
        assertEquals(0xFFE8A33D.toInt(), Cards.parseAccent("#E8A33D"))
        assertEquals(0xFFE8A33D.toInt(), Cards.parseAccent("#e8a33d"))
        assertEquals(0xFFE8A33D.toInt(), Cards.parseAccent("#ffe8a33d"))
        // what the resource compiler hands back
        assertEquals(0xFFE8A33D.toInt(), Cards.parseAccent("#80E8A33D"))
        // alpha is dropped
        assertEquals(0, Cards.parseAccent("E8A33D"))
        assertEquals(0, Cards.parseAccent("#E8A"))
        assertEquals(0, Cards.parseAccent("#GGGGGG"))
        assertEquals(0, Cards.parseAccent("#E8A33D "))
        assertEquals(0, Cards.parseAccent("@2131099648"))
        assertEquals(0, Cards.parseAccent(null))
        assertEquals(0, Cards.parseAccent("#ffffffffffffffffffffff"))
    }

    @Test
    public open fun digestFormatting() {
        assertEquals("00ff10", Cards.hex(byteArrayOf(0, 0xff.toByte(), 0x10)))
        assertEquals("7f3a 91c0 b2e4", Cards.shortDigest(DIGEST_A))
        assertEquals(
            "7f3a 91c0 b2e4 0000 0000 0000 0000 0000\n0000 0000 0000 0000 0000 0000 0000 abcd",
            Cards.longDigest(DIGEST_A),
        )
        assertEquals("0202 281b b726", Cards.shortDigest(DIGEST_B))
        assertEquals("abc", Cards.shortDigest("abc"))
    }

    // ---- parser
    // ----------------------------------------------------------------------------------

    @Throws(Exception::class)
    @Test
    public open fun parsesTheReferenceCard() {
        val d: Cards.Declared =
            Cards.parse(
                xml(
                    doc()
                        .tag(
                            "card",
                            attrs(
                                "spec",
                                "1",
                                "label",
                                "Retro",
                                "caption",
                                "NES games",
                                "accent",
                                "#E8A33D",
                            ),
                        )
                        .end()
                )
            )
        assertEquals(1, d.spec)
        assertEquals("Retro", d.label)
        assertEquals("NES games", d.caption)
        assertEquals(0xFFE8A33D.toInt(), d.accent)
    }

    @Throws(Exception::class)
    @Test
    public open fun parsesTheCompiledForms() {
        // aapt2 stores spec as an integer and accent as a colour; the parser hands back "1" and
        // "#ffe8a33d".
        val d: Cards.Declared =
            Cards.parse(
                xml(
                    doc()
                        .tag(
                            "card",
                            attrs(
                                "spec",
                                "1",
                                "label",
                                "Retro",
                                "accent",
                                "#ffe8a33d",
                                "colour",
                                "blue",
                            ),
                        )
                        .end()
                )
            )
        assertEquals(1, d.spec)
        assertNull(d.caption)
        assertEquals(0xFFE8A33D.toInt(), d.accent)
    }

    @Throws(Exception::class)
    @Test
    public open fun parserIgnoresChildrenAndUnknownAttributes() {
        val d: Cards.Declared =
            Cards.parse(
                xml(
                    doc()
                        .tag("card", attrs("spec", "1", "label", "Retro", "note", "x"))
                        .tag("extra", attrs("value", "x"))
                        .close()
                        .text("hello")
                        .end()
                )
            )
        assertEquals("Retro", d.label)
        assertEquals(0, d.accent)
    }

    @Test
    public open fun parserRejectsWrongRootMissingSpecAndReferences() {
        rejects(doc().tag("module", attrs("spec", "1", "label", "Retro")).end(), "root element")
        rejects(doc().tag("card", attrs("label", "Retro")).end(), "spec")
        rejects(doc().tag("card", attrs("spec", "one", "label", "Retro")).end(), "spec")
        rejects(doc().tag("card", attrs("spec", "1")).end(), "label is missing")
        rejects(doc().tag("card", attrs("spec", "1", "label", "@2131820545")).end(), "reference")
        rejects(
            doc().tag("card", attrs("spec", "1", "label", "Retro", "accent", "@2131099648")).end(),
            "reference",
        )
        rejects(
            doc().tag("card", attrs("spec", "1", "label", "Retro", "accent", "orange")).end(),
            "accent",
        )
        rejects(doc().end(), "no <card>")
    }

    @Test
    public open fun parserRejectsTwoRootElements() {
        rejects(
            doc()
                .tag("card", attrs("spec", "1", "label", "Retro"))
                .close()
                .tag("card", attrs("spec", "1", "label", "Other"))
                .end(),
            "more than one root",
        )
    }

    @Throws(Exception::class)
    @Test
    public open fun unsupportedSpecIsParsedThenRejectedByTheCaller() {
        val d: Cards.Declared =
            Cards.parse(xml(doc().tag("card", attrs("spec", "2", "label", "Retro")).end()))
        assertEquals(2, d.spec)
    }

    @Test
    public open fun parserRejectsDeepNesting() {
        val d: Doc = doc().tag("card", attrs("spec", "1", "label", "Retro"))
        run {
            var i: Int = 0
            while (i < 4) {
                d.tag("a", attrs())
                i++
            }
        }
        rejects(d.end(), "deeper")
    }

    @Test
    public open fun parserRejectsTooManyEvents() {
        val d: Doc = doc().tag("card", attrs("spec", "1", "label", "Retro"))
        run {
            var i: Int = 0
            while (i < 40) {
                d.tag("a", attrs()).close()
                i++
            }
        }
        rejects(d.end(), "events")
    }

    @Test
    public open fun parserRejectsLongValuesBeforeLookingAtThem() {
        val big: CharArray = CharArray(40 * 1024)
        Arrays.fill(big, 'A')
        rejects(doc().tag("card", attrs("spec", "1", "label", String(big))).end(), "longer than")
        rejects(
            doc().tag("card", attrs("spec", "1", "label", "Retro", "caption", String(big))).end(),
            "longer than",
        )
        rejects(doc().tag("card", attrs("spec", "1234", "label", "Retro")).end(), "spec")
    }

    @Test
    public open fun parserRejectsTooManyAttributes() {
        val kv: MutableList<String> = ArrayList(Arrays.asList("spec", "1", "label", "Retro"))
        run {
            var i: Int = 0
            while (i < 20) {
                kv.addAll(Arrays.asList("x" + i, "y"))
                i++
            }
        }
        rejects(doc().tag("card", attrs(*kv.toTypedArray())).end(), "attributes")
    }

    // ---- app label, clashes, ordering
    // ------------------------------------------------------------

    @Test
    public open fun cleanLabelStripsFormattingAndBounds() {
        assertEquals("Netflix", Cards.cleanLabel("Netflix\u202E", "io.example"))
        assertEquals("a b", Cards.cleanLabel("a\n\nb", "io.example"))
        assertEquals("a b c", Cards.cleanLabel("  a \t b\u2028c  ", "io.example"))
        assertEquals("Zero width", Cards.cleanLabel("Zero\u200D width\u200B", "io.example"))
        assertEquals("Retro", Cards.cleanLabel("Retro", "io.example"))
        assertEquals("io.example", Cards.cleanLabel("", "io.example"))
        assertEquals("io.example", Cards.cleanLabel("\u202E\n\u0000", "io.example"))
        assertEquals("io.example", Cards.cleanLabel(null, "io.example"))
        val big: CharArray = CharArray(100)
        Arrays.fill(big, 'x')
        assertEquals(40, Cards.cleanLabel(String(big), "io.example").length)
        // 39 letters then an emoji (a surrogate pair): the pair does not fit in 40 and is left out
        // whole.
        val emoji: String = String(Character.toChars(0x1F3AE))
        assertEquals(39, Cards.cleanLabel(String(big, 0, 39) + emoji + "y", "io.example").length)
        assertEquals(
            String(big, 0, 38) + emoji,
            Cards.cleanLabel(String(big, 0, 38) + emoji + "y", "io.example"),
        )
    }

    @Test
    public open fun resolveClashesKeepsTheOwnersDecision() {
        val decided: Cards.Card = card("io.example.retro", "Games", Cards.State.SHOWN)
        val newcomer: Cards.Card = card("io.example.late", "games", Cards.State.NEW)
        val other: Cards.Card = card("io.example.other", "Other", Cards.State.NEW)
        val kept: MutableList<Cards.Card> =
            Cards.resolveClashes(
                Arrays.asList(newcomer, decided, other),
                recordsFor("io.example.retro", 100),
            )
        assertEquals(Arrays.asList(decided, other), kept)
        // A hidden decision is still a decision.
        val hidden: Cards.Card = card("io.example.retro", "Games", Cards.State.HIDDEN)
        assertEquals(
            Arrays.asList(hidden),
            Cards.resolveClashes(
                Arrays.asList(hidden, newcomer),
                recordsFor("io.example.retro", 100),
            ),
        )
    }

    @Test
    public open fun resolveClashesOldestDecisionWins() {
        val older: Cards.Card = card("io.example.b", "Games", Cards.State.SHOWN)
        val newer: Cards.Card = card("io.example.a", "Games", Cards.State.SHOWN)
        var kept: MutableList<Cards.Card> =
            Cards.resolveClashes(
                Arrays.asList(newer, older),
                recordsFor("io.example.a", 200, "io.example.b", 100),
            )
        assertEquals(Arrays.asList(older), kept)
        // Same first seen: the smaller package name wins.
        kept =
            Cards.resolveClashes(
                Arrays.asList(older, newer),
                recordsFor("io.example.a", 100, "io.example.b", 100),
            )
        assertEquals(Arrays.asList(newer), kept)
    }

    @Test
    public open fun resolveClashesDropsTwoPendingAndLeavesTheRest() {
        val p1: Cards.Card = card("io.example.a", "Games", Cards.State.NEW)
        val p2: Cards.Card = card("io.example.b", "GAMES", Cards.State.RESIGNED)
        val alone: Cards.Card = card("io.example.c", "Alone", Cards.State.NEW)
        assertEquals(
            Arrays.asList(alone),
            Cards.resolveClashes(Arrays.asList(p1, alone, p2), TreeMap()),
        )
        assertEquals(
            Arrays.asList(p1, alone),
            Cards.resolveClashes(Arrays.asList(p1, alone), TreeMap()),
        )
        assertTrue(Cards.resolveClashes(ArrayList(), TreeMap()).isEmpty())
    }

    @Test
    public open fun shownFiltersOrdersAndCaps() {
        val all: MutableList<Cards.Card> = ArrayList()
        all.add(card("io.example.hidden", "Aardvark", Cards.State.HIDDEN))
        all.add(card("io.example.new", "Aardvark", Cards.State.NEW))
        all.add(card("io.example.z", "beta", Cards.State.SHOWN))
        all.add(card("io.example.y", "Beta", Cards.State.SHOWN))
        run {
            var i: Int = 0
            while (i < 9) {
                all.add(
                    card(
                        "io.example.p" + i,
                        "Card " + ('a'.toInt() + i).toChar(),
                        Cards.State.SHOWN,
                    )
                )
                i++
            }
        }
        val shown: MutableList<Cards.Card> = Cards.shown(all)
        assertEquals(Cards.MAX_SHOWN, shown.size)
        assertEquals("io.example.y", shown.get(0).pkg)
        // "Beta" and "beta" tie on label, package decides
        assertEquals("io.example.z", shown.get(1).pkg)
        assertEquals("Card a", shown.get(2).label)
        assertEquals("Card f", shown.get(7).label)
        for (c: Cards.Card in shown) assertEquals(Cards.State.SHOWN, c.state)
    }

    @Test
    public open fun firstPendingIsByPackage() {
        assertNull(Cards.firstPending(ArrayList()))
        val all: MutableList<Cards.Card> =
            Arrays.asList(
                card("io.example.c", "C", Cards.State.NEW),
                card("io.example.a", "A", Cards.State.SHOWN),
                card("io.example.b", "B", Cards.State.RESIGNED),
                card("io.example.d", "D", Cards.State.HIDDEN),
            )
        assertEquals("io.example.b", Cards.firstPending(all)!!.pkg)
        assertNull(Cards.firstPending(Arrays.asList(all.get(1), all.get(3))))
    }

    // ---- character checks
    // ------------------------------------------------------------------------

    @Test
    public open fun packageNames() {
        assertTrue(Cards.isPackageName("io.example.a"))
        assertTrue(Cards.isPackageName("com.netflix.ninja"))
        assertTrue(Cards.isPackageName("a_b.c9"))
        assertFalse(Cards.isPackageName("example"))
        assertFalse(Cards.isPackageName("io."))
        assertFalse(Cards.isPackageName(".io"))
        assertFalse(Cards.isPackageName("io..a"))
        assertFalse(Cards.isPackageName("io.1a"))
        assertFalse(Cards.isPackageName("1io.a"))
        assertFalse(Cards.isPackageName("io.a\""))
        assertFalse(Cards.isPackageName("io.a b"))
        assertFalse(Cards.isPackageName(""))
        assertFalse(Cards.isPackageName(null))
        val big: CharArray = CharArray(260)
        Arrays.fill(big, 'a')
        assertFalse(Cards.isPackageName("io." + String(big)))
    }

    @Test
    public open fun characterClasses() {
        assertTrue(Cards.isText(""))
        assertTrue(Cards.isText("Kid's TV+ 2.0-beta & more"))
        assertFalse(Cards.isText("a\tb"))
        assertFalse(Cards.isText("caf\u00e9"))
        assertTrue(Cards.isDigits("007"))
        assertFalse(Cards.isDigits(""))
        assertFalse(Cards.isDigits("1a"))
        assertTrue(Cards.isHex("0aF", false))
        assertFalse(Cards.isHex("0aF", true))
        assertFalse(Cards.isHex("0g", false))
        assertTrue(Cards.isDigest(DIGEST_A))
        assertFalse(Cards.isDigest(DIGEST_A.toUpperCase()))
        assertFalse(Cards.isDigest(DIGEST_A + "0"))
    }

    @Test
    public open fun decodeRecordIsExact() {
        val line: String =
            "{\"package\":\"io.example.a\",\"signer_sha256\":\"" +
                DIGEST_A +
                "\",\"label\":\"retro\",\"decision\":\"show\",\"first_seen\":1,\"decided_at\":2}"
        val r: Cards.Record = Cards.decodeRecord(line)!!
        assertNotNull(r)
        assertEquals("io.example.a", r.pkg)
        assertEquals("retro", r.label)
        assertEquals(1L, r.firstSeen)
        assertEquals(2L, r.decidedAt)
        assertNull(Cards.decodeRecord(line + " "))
        assertNull(Cards.decodeRecord(line.substring(0, line.length - 1)))
        assertNull(Cards.decodeRecord(line.replace("\"first_seen\":1", "\"first_seen\":1 ")))
        assertNull(Cards.decodeRecord(line.replace("\"decided_at\":2", "\"decided_at\":")))
        assertNull(
            Cards.decodeRecord(
                line.replace("\"decided_at\":2", "\"decided_at\":1234567890123456789")
            )
        )
        assertNull(Cards.decodeRecord(line.replace("signer_sha256", "signer")))
        assertNull(Cards.decodeRecord(line.replace("\"label\":\"retro\"", "\"label\":\"Retro\"")))
        // not folded
        assertNull(Cards.decodeRecord(line.replace("\"label\":\"retro\"", "\"label\":\"\"")))
        assertNull(Cards.decodeRecord(line.replace("\"label\":\"retro\",", "")))
        assertNull(Cards.decodeRecord(""))
        assertNull(Cards.decodeRecord("{"))
    }

    // ---- decision file (cards.json)
    // --------------------------------------------------------------

    @Test
    public open fun storeRoundTrip() {
        val `in`: MutableMap<String, Cards.Record> = TreeMap()
        `in`.put(
            "io.github.udhaykumarbala.retro",
            Cards.Record(
                "io.github.udhaykumarbala.retro",
                DIGEST_B,
                "retro",
                "show",
                1700000000000L,
                1700000001000L,
            ),
        )
        `in`.put(
            "io.example.spoof",
            Cards.Record(
                "io.example.spoof",
                DIGEST_A,
                "netflix",
                "hide",
                1700000002000L,
                1700000003000L,
            ),
        )
        val text: String = Cards.encode(`in`)
        assertEquals(
            "{\"version\":2,\"records\":[\n" +
                "{\"package\":\"io.example.spoof\",\"signer_sha256\":\"" +
                DIGEST_A +
                "\",\"label\":\"netflix\",\"decision\":\"hide\",\"first_seen\":1700000002000,\"decided_at\":1700000003000},\n" +
                "{\"package\":\"io.github.udhaykumarbala.retro\",\"signer_sha256\":\"" +
                DIGEST_B +
                "\",\"label\":\"retro\",\"decision\":\"show\",\"first_seen\":1700000000000,\"decided_at\":1700000001000}\n" +
                "]}\n",
            text,
        )
        val out: MutableMap<String, Cards.Record> = Cards.decode(text)!!
        assertNotNull(out)
        assertEquals(2, out.size)
        assertEquals("show", out.get("io.github.udhaykumarbala.retro")!!.decision)
        assertEquals("retro", out.get("io.github.udhaykumarbala.retro")!!.label)
        assertEquals(DIGEST_B, out.get("io.github.udhaykumarbala.retro")!!.digest)
        assertEquals(1700000000000L, out.get("io.github.udhaykumarbala.retro")!!.firstSeen)
        assertEquals(1700000003000L, out.get("io.example.spoof")!!.decidedAt)
    }

    @Test
    public open fun emptyStoreRoundTrip() {
        val text: String = Cards.encode(TreeMap())
        assertEquals("{\"version\":2,\"records\":[\n]}\n", text)
        val out: MutableMap<String, Cards.Record> = Cards.decode(text)!!
        assertNotNull(out)
        assertTrue(out.isEmpty())
    }

    @Test
    public open fun decodeRejectsAnythingElse() {
        val good: String = Cards.encode(one("io.example.a", DIGEST_A, "show"))
        assertNull(Cards.decode(null))
        assertNull(Cards.decode(""))
        assertNull(Cards.decode("{}"))
        assertNull(Cards.decode("[]"))
        assertNull(Cards.decode(good.replace("show", "yes")))
        assertNull(Cards.decode(good.replace(DIGEST_A, DIGEST_A.substring(1))))
        assertNull(Cards.decode(good.replace(DIGEST_A, DIGEST_A.toUpperCase())))
        assertNull(Cards.decode(good.replace("io.example.a", "io.example.a\",\"x\":\"")))
        assertNull(Cards.decode(good.replace("io.example.a", "example")))
        // no dot
        assertNull(Cards.decode(good.replace("io.example.a", "io.1example.a")))
        // bad segment
        assertNull(Cards.decode(good.replace("\"version\":2", "\"version\":1")))
        // the old format, without labels
        assertNull(Cards.decode(good.replace("]}", "")))
        assertNull(Cards.decode(good.replace("1700", "-170")))
        assertNull(Cards.decode(good + "garbage"))
        // Missing comma between records, and the same package twice.
        val two: MutableMap<String, Cards.Record> = one("io.example.a", DIGEST_A, "show")
        two.put("io.example.b", Cards.Record("io.example.b", DIGEST_B, "b", "hide", 1, 2))
        val pair: String = Cards.encode(two)
        assertNotNull(Cards.decode(pair))
        assertNull(Cards.decode(pair.replace("},\n", "}\n")))
        assertNull(Cards.decode(pair.replace("io.example.b", "io.example.a")))
    }

    @Test
    public open fun decodeCapsSizeAndCount() {
        val many: MutableMap<String, Cards.Record> = TreeMap()
        run {
            var i: Int = 0
            while (i < Cards.MAX_RECORDS + 1) {
                val pkg: String = "io.example.p" + i
                many.put(
                    pkg,
                    Cards.Record(pkg, DIGEST_A, "card" + i, "hide", (i).toLong(), (i).toLong()),
                )
                i++
            }
        }
        val text: String = Cards.encode(many)
        // encode drops the oldest beyond the cap
        val out: MutableMap<String, Cards.Record> = Cards.decode(text)!!
        assertNotNull(out)
        assertEquals(Cards.MAX_RECORDS, out.size)
        assertFalse(out.containsKey("io.example.p0"))
        // decidedAt 0 was the oldest
        // A file with one record too many cannot come from encode; it is invalid.
        val lines: Array<String> = text.split(Regex("\n")).toTypedArray()
        val forged: StringBuilder = StringBuilder(lines[0]).append('\n')
        run {
            var i: Int = 1
            while (i < lines.size - 1) {
                forged.append(lines[i]).append(if (i == lines.size - 2) ",\n" else "\n")
                i++
            }
        }
        forged
            .append("{\"package\":\"io.example.extra\",\"signer_sha256\":\"")
            .append(DIGEST_A)
            .append("\",\"decision\":\"hide\",\"first_seen\":1,\"decided_at\":1}\n]}\n")
        assertNull(Cards.decode(forged.toString()))
        val huge: CharArray = CharArray(70 * 1024)
        Arrays.fill(huge, ' ')
        assertNull(Cards.decode(String(huge)))
    }

    @Test
    public open fun encodeRefusesAnInvalidRecord() {
        try {
            Cards.encode(one("io.example.a", "nothex", "show"))
            fail()
        } catch (expected: IllegalArgumentException) {}
        try {
            Cards.encode(one("io.example.a\"", DIGEST_A, "show"))
            fail()
        } catch (expected: IllegalArgumentException) {}
    }

    @Throws(Exception::class)
    @Test
    public open fun quarantineMovesTheBadFileAside() {
        val dir: File = File.createTempFile("cards", "dir")
        assertTrue(dir.delete() && dir.mkdir())
        val store: File = File(dir, Cards.STORE_FILE)
        FileOutputStream(store).use { out: FileOutputStream ->
            out.write("not json".toByteArray(StandardCharsets.UTF_8))
        }
        assertTrue(Cards.quarantine(store))
        val bad: File = File(dir, Cards.STORE_FILE + ".bad")
        assertFalse(store.exists())
        assertTrue(bad.exists())
        // A second bad file replaces the first; the evidence is the latest one.
        FileOutputStream(store).use { out: FileOutputStream ->
            out.write("still not json".toByteArray(StandardCharsets.UTF_8))
        }
        assertTrue(Cards.quarantine(store))
        assertEquals(14, bad.length())
        assertTrue(bad.delete() && dir.delete())
    }

    @Test
    public open fun captionCannotClaimEndorsement() {
        assertNull(Cards.checkCaption("NES games"))
        assertNotNull(Cards.checkCaption("Official Netflix app"))
        assertNotNull(Cards.checkCaption("VERIFIED by Google"))
        assertNotNull(Cards.checkCaption("ver-ified"))
        // folding removes the hyphen
    }

    @Test
    public open fun relabelledCardIsPendingAgain() {
        // A card the owner decided on, whose label then changed, is treated like a new card: it
        // does
        // not win a name clash, and the clash rule drops both undecided cards.
        val renamed: Cards.Card = card("io.example.retro", "Netflix", Cards.State.RELABELLED)
        val other: Cards.Card = card("io.example.other", "netflix", Cards.State.NEW)
        assertTrue(renamed.pending())
        assertTrue(
            Cards.resolveClashes(Arrays.asList(renamed, other), recordsFor("io.example.retro", 100))
                .isEmpty()
        )
        assertEquals(
            renamed,
            Cards.firstPending(Arrays.asList(card("io.example.a", "A", Cards.State.SHOWN), renamed)),
        )
    }

    @Test
    public open fun isFoldedIsStrict() {
        assertTrue(Cards.isFolded("retro"))
        assertTrue(Cards.isFolded("nes2"))
        assertFalse(Cards.isFolded(""))
        assertFalse(Cards.isFolded("Retro"))
        assertFalse(Cards.isFolded("re tro"))
        assertFalse(Cards.isFolded("abcdefghijklmnopqrstuvwxy"))
        // 25
    }

    // ---- a scripted XmlPullParser
    // ----------------------------------------------------------------

    /** One parser event: type, depth, name and attributes (START_TAG only). */
    private final class Event {
        @JvmField internal val type: Int

        @JvmField internal val depth: Int

        @JvmField internal val name: String?

        @JvmField internal val attrs: MutableMap<String, String>?

        internal constructor(
            type: Int,
            depth: Int,
            name: String?,
            attrs: MutableMap<String, String>?,
        ) {
            this.type = type
            this.depth = depth
            this.name = name
            this.attrs = attrs
        }
    }

    private final class Doc {
        @JvmField internal val events: MutableList<Event> = ArrayList()

        @JvmField internal var depth: Int = 0

        internal fun tag(name: String?, attrs: MutableMap<String, String>?): Doc {
            events.add(Event(XmlPullParser.START_TAG, ++depth, name, attrs))
            return this
        }

        internal fun close(): Doc {
            events.add(Event(XmlPullParser.END_TAG, depth, null, null))
            depth -= 1
            return this
        }

        internal fun text(s: String): Doc {
            events.add(Event(XmlPullParser.TEXT, depth, s, null))
            return this
        }

        internal fun end(): MutableList<Event> {
            while (depth > 0) close()
            events.add(Event(XmlPullParser.END_DOCUMENT, 0, null, null))
            return events
        }
    }

    companion object {
        private val DIGEST_A: String =
            "7f3a91c0b2e4000000000000000000000000000000000000000000000000abcd"

        private val DIGEST_B: String =
            "0202281bb726dbc12b82622dee50a278656128a82204db3cf055f8f5c006e405"

        @JvmStatic
        private fun rejects(events: MutableList<Event>, reasonPart: String) {
            try {
                Cards.parse(xml(events))
                fail("expected rejection containing '" + reasonPart + "'")
            } catch (e: Cards.CardException) {
                assertTrue(e.message, e.message!!.contains(reasonPart))
            } catch (e: Exception) {
                fail("expected CardException, got " + e)
            }
        }

        @JvmStatic
        private fun card(pkg: String, label: String, state: Cards.State): Cards.Card {
            return Cards.Card(pkg, null, label, label, null, 0, DIGEST_A, state)
        }

        @JvmStatic
        private fun recordsFor(vararg pkgAndFirstSeen: Any): MutableMap<String, Cards.Record> {
            val m: MutableMap<String, Cards.Record> = TreeMap()
            run {
                var i: Int = 0
                while (i < pkgAndFirstSeen.size) {
                    val pkg: String = pkgAndFirstSeen[i] as String
                    val seen: Long = (pkgAndFirstSeen[i + 1] as Number).toLong()
                    m.put(pkg, Cards.Record(pkg, DIGEST_A, "games", "show", seen, seen))
                    i += 2
                }
            }
            return m
        }

        @JvmStatic
        private fun one(
            pkg: String,
            digest: String,
            decision: String,
        ): MutableMap<String, Cards.Record> {
            val m: MutableMap<String, Cards.Record> = TreeMap()
            m.put(pkg, Cards.Record(pkg, digest, "a", decision, 1700000000000L, 1700000000000L))
            return m
        }

        @JvmStatic
        private fun doc(): Doc {
            val d: Doc = Doc()
            d.events.add(Event(XmlPullParser.START_DOCUMENT, 0, null, null))
            return d
        }

        @JvmStatic
        private fun attrs(vararg kv: String): MutableMap<String, String> {
            val m: MutableMap<String, String> = LinkedHashMap()
            run {
                var i: Int = 0
                while (i < kv.size) {
                    m.put(kv[i], kv[i + 1])
                    i += 2
                }
            }
            return m
        }

        /**
         * Replays the events through the XmlPullParser interface, the way the compiled resource
         * parser would.
         */
        @JvmStatic
        private fun xml(events: MutableList<Event>): XmlPullParser {
            val at: IntArray = intArrayOf(0)
            val h: InvocationHandler = InvocationHandler { proxy, method, args ->
                run {
                    val e: Event = events.get(at[0])
                    val keys: MutableList<String> =
                        if (e.attrs == null) ArrayList() else ArrayList(e.attrs.keys)
                    when (method.getName()) {
                        "getEventType" -> {
                            return@run e.type
                        }
                        "next" -> {
                            if (e.type == XmlPullParser.END_DOCUMENT)
                                return@run XmlPullParser.END_DOCUMENT
                            at[0]++
                            return@run events.get(at[0]).type
                        }
                        "getDepth" -> {
                            return@run e.depth
                        }
                        "getName" -> {
                            return@run e.name
                        }
                        "getAttributeCount" -> {
                            return@run keys.size
                        }
                        "getAttributeNamespace" -> {
                            return@run ""
                        }
                        "getAttributeName" -> {
                            return@run keys.get(args[0] as Int)
                        }
                        "getAttributeValue" -> {
                            if (args.size == 1) return@run e.attrs!!.get(keys.get(args[0] as Int))
                            return@run e.attrs!!.get(args[1] as String)
                        }
                        else -> {
                            throw UnsupportedOperationException(method.getName())
                        }
                    }
                }
            }
            return Proxy.newProxyInstance(
                XmlPullParser::class.java.getClassLoader(),
                arrayOf<Class<*>>(XmlPullParser::class.java),
                h,
            ) as XmlPullParser
        }
    }
}
