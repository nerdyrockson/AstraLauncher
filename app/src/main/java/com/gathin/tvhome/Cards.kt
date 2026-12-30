package com.gathin.tvhome

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.pm.Signature
import android.content.pm.SigningInfo
import android.content.res.Resources
import android.content.res.XmlResourceParser
import android.os.Build
import android.util.AtomicFile
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.ArrayList
import java.util.Arrays
import java.util.Collections
import java.util.HashMap
import java.util.HashSet
import java.util.TreeMap
import java.util.function.Supplier
import org.xmlpull.v1.XmlPullParser

/**
 * Module cards (docs/specs/card.md): an installed app can declare a card for its tile, with its own
 * label, caption and glow colour. Nothing is shown until the TV owner says so on the prompt; the
 * decision is pinned to the app's signing certificate in the launcher's private storage.
 *
 * Discovery, parsing, the signer digest and the decision file live here, with no UI code, so the
 * part that reads untrusted input can be read on its own. Every module input is bounded and every
 * card is read inside its own try: a bad card is dropped with one log line, never a crash.
 *
 * No regular expressions and nothing in a static initialiser that can throw: the launcher's regex
 * engine (ICU) differs from the desktop JVM's, and a failure while loading this class would take
 * Home down. Every check is a plain character loop; see {@link CardFeature} for the guard around
 * every call into this class.
 */
final internal class Cards {

    internal enum class State {
        /** No record for this package: the prompt is due. */
        NEW,
        /**
         * The record was made for a different signing key: it no longer applies and the prompt is
         * due.
         */
        RESIGNED,
        /**
         * The card's label changed since the owner decided: the decision was for another name, the
         * prompt is due.
         */
        RELABELLED,
        SHOWN,
        HIDDEN,
    }

    /** A valid card found on this TV, with the owner's decision for its current signer. */
    final internal class Card {
        @JvmField internal val pkg: String

        @JvmField internal val component: ComponentName?

        @JvmField internal val label: String

        /** The app's own label, the one Settings shows. */
        @JvmField internal val appLabel: String

        /** Null when the card has none. */
        @JvmField internal val caption: String?

        /** Opaque ARGB, or 0 when the card sets none. */
        @JvmField internal val accent: Int

        /** SHA-256 of the signing certificate, 64 lower case hex characters. */
        @JvmField internal val digest: String

        @JvmField internal val state: State

        internal constructor(
            pkg: String,
            component: ComponentName?,
            label: String,
            appLabel: String,
            caption: String?,
            accent: Int,
            digest: String,
            state: State,
        ) {
            this.pkg = pkg
            this.component = component
            this.label = label
            this.appLabel = appLabel
            this.caption = caption
            this.accent = accent
            this.digest = digest
            this.state = state
        }

        internal fun pending(): Boolean {
            return state === State.NEW || state === State.RESIGNED || state === State.RELABELLED
        }
    }

    /**
     * The owner's decision for one package, valid only while the package is signed with this key
     * and its card keeps the name (folded) it had when the owner decided.
     */
    final internal class Record {
        @JvmField internal val pkg: String

        @JvmField internal val digest: String

        /** The card's label as {@link #fold} wrote it at decision time. */
        @JvmField internal val label: String

        @JvmField internal val decision: String

        @JvmField internal val firstSeen: Long

        @JvmField internal val decidedAt: Long

        internal constructor(
            pkg: String,
            digest: String,
            label: String,
            decision: String,
            firstSeen: Long,
            decidedAt: Long,
        ) {
            this.pkg = pkg
            this.digest = digest
            this.label = label
            this.decision = decision
            this.firstSeen = firstSeen
            this.decidedAt = decidedAt
        }
    }

    /** The attributes of a `<card>` element after the limits were checked. */
    final internal class Declared {
        @JvmField internal val spec: Int

        @JvmField internal val label: String

        @JvmField internal val caption: String?

        @JvmField internal val accent: Int

        internal constructor(spec: Int, label: String, caption: String?, accent: Int) {
            this.spec = spec
            this.label = label
            this.caption = caption
            this.accent = accent
        }
    }

    /** A card rejected for a stated reason; the reason goes to logcat under {@link #TAG}. */
    final internal class CardException : Exception {
        internal constructor(reason: String) : super(reason) {}
    }

    private constructor() {}

    // ---- discovery
    // -------------------------------------------------------------------------------

    // ---- parser
    // ----------------------------------------------------------------------------------

    // ---- validators (pure Java, unit tested)
    // -----------------------------------------------------

    // ---- character checks (no regular expressions, see the class comment) -----------------------

    // ---- signer
    // ----------------------------------------------------------------------------------

    // ---- decision file (cards.json)
    // --------------------------------------------------------------

    // ---- self-check
    // ------------------------------------------------------------------------------

    companion object {
        /** One place for the names a module declares; see docs/specs/card.md. */
        @JvmField internal val CATEGORY: String = "com.gathin.tvhome.category.DOCK_CARD"

        @JvmField internal val META_DATA: String = "com.gathin.tvhome.card"

        @JvmField internal val SPEC_SUPPORTED: Int = 1

        /** logcat tag for every rejection: `logcat -s TvHomeCards`. */
        @JvmField internal val TAG: String = "TvHomeCards"

        // Limits. Declared: cards read per resume. Shown: cards rendered as tiles. Records:
        // decisions remembered.
        @JvmField internal val MAX_DECLARED: Int = 32

        @JvmField internal val MAX_SHOWN: Int = 8

        @JvmField internal val MAX_RECORDS: Int = 128

        // XML: events walked and nesting depth before the card is rejected; attributes read on the
        // root.
        @JvmField internal val MAX_EVENTS: Int = 64

        @JvmField internal val MAX_DEPTH: Int = 2

        @JvmField internal val MAX_ATTRIBUTES: Int = 16

        @JvmField internal val LABEL_MAX: Int = 24

        @JvmField internal val CAPTION_MAX: Int = 32

        @JvmField internal val STORE_FILE: String = "cards.json"

        @JvmField internal val DECISION_SHOW: String = "show"

        @JvmField internal val DECISION_HIDE: String = "hide"

        /**
         * Label and caption punctuation; letters, digits and the space are the rest of the alphabet
         * (ASCII only).
         */
        private val TEXT_PUNCTUATION: String = ".&+'-"

        /** Words that imply endorsement: rejected anywhere in a label (folded form). */
        private val RESERVED_ANYWHERE: Array<String> = arrayOf("verified", "official")

        /**
         * Names the launcher's own UI renders (pills, tiles, the Inputs menu): rejected as a whole
         * label.
         */
        private val RESERVED_EXACT: MutableSet<String> =
            HashSet(
                Arrays.asList(
                    "tvvibehack",
                    "cleanyourtv",
                    "settings",
                    "inputs",
                    "livetv",
                    "home",
                    "defaulthome",
                    "wifi",
                    "av",
                )
            )

        /** "HDMI", "HDMI 1", "HDMI2"... */
        private val RESERVED_PREFIX: String = "hdmi"

        /**
         * Every valid card installed on this TV, with its state under the given records. One cheap
         * PackageManager query when no app declares a card; the app list is only walked when one
         * does. hidden is the launcher's hidden_apps as in force (config.xml or a theme overlay):
         * no card for those. The decision records are only read when some app declares a card, and
         * leanback is the launcher's own LEANBACK_LAUNCHER query, so the app list isn't queried
         * twice.
         */
        @JvmStatic
        internal fun discover(
            ctx: Context,
            hidden: MutableSet<String>,
            recordSource: Supplier<MutableMap<String, Record>>,
            leanback: MutableList<ResolveInfo>,
        ): MutableList<Card> {
            if ((ctx.getApplicationInfo().flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0)
                selfCheck()
            val out: MutableList<Card> = ArrayList()
            val pm: PackageManager = ctx.getPackageManager()
            var declared: MutableList<ResolveInfo>
            try {
                declared =
                    pm.queryIntentActivities(
                        Intent(Intent.ACTION_MAIN).addCategory(CATEGORY),
                        PackageManager.GET_META_DATA,
                    )
            } catch (e: Exception) {
                Log.w(TAG, "card query failed: " + e)
                return out
            }
            if (declared.isEmpty()) return out
            val records: MutableMap<String, Record> = recordSource.get()

            // What the card must agree with: the activities shown as tiles, and the names already
            // on screen.
            val tiles: MutableSet<String> = HashSet()
            val names: MutableMap<String, MutableSet<String>> = HashMap()
            for (ri: ResolveInfo in leanback) {
                if (ri.activityInfo == null) continue
                val pkg: String = ri.activityInfo.packageName
                tiles.add(ComponentName(pkg, ri.activityInfo.name).flattenToString())
                try {
                    addName(names, ri.loadLabel(pm).toString(), pkg)
                    addName(names, ri.activityInfo.applicationInfo.loadLabel(pm).toString(), pkg)
                } catch (e: Exception) {
                    Log.w(TAG, pkg + ": label unreadable, " + e)
                    // an app with broken resources; not a card problem
                }
            }
            val uiNames: MutableSet<String> = uiNames(ctx.getResources())
            val seen: MutableSet<String> = HashSet()

            var n: Int = 0
            for (ri: ResolveInfo in declared) {
                if (++n > MAX_DECLARED) {
                    Log.w(
                        TAG,
                        "more than " + MAX_DECLARED + " cards declared; the rest are ignored",
                    )
                    break
                }
                val pkg: String = if (ri.activityInfo != null) ri.activityInfo.packageName else "?"
                try {
                    val card: Card = read(ctx, pm, ri, tiles, names, uiNames, hidden, seen, records)
                    seen.add(card.pkg)
                    out.add(card)
                } catch (e: CardException) {
                    Log.w(TAG, pkg + ": " + e.message)
                } catch (e: Exception) {
                    // Package gone between the query and the read, a resource that is not XML, and
                    // anything else.
                    Log.w(TAG, pkg + ": " + e)
                }
            }

            val kept: MutableList<Card> = resolveClashes(out, records)
            for (c: Card in out) {
                if (!kept.contains(c))
                    Log.w(TAG, c.pkg + ": another card is also named '" + c.label + "'")
            }
            return kept
        }

        /**
         * Cards that share a folded label: the one the owner already decided on keeps its name (the
         * oldest decision wins, then the smaller package name), every other card in the group is
         * dropped. A group without a decided card is dropped entirely, so nobody is asked about a
         * contested name. A decision the owner made is never undone by a newer install.
         */
        @JvmStatic
        internal fun resolveClashes(
            cards: MutableList<Card>,
            records: MutableMap<String, Record>,
        ): MutableList<Card> {
            val groups: MutableMap<String, MutableList<Card>> = HashMap()
            for (c: Card in cards) {
                val key: String = fold(c.label)
                var group: MutableList<Card>? = groups.get(key)
                if (group == null) {
                    group = ArrayList()
                    groups[key] = group
                }
                group!!.add(c)
            }
            val kept: MutableList<Card> = ArrayList()
            for (c: Card in cards) {
                val group: MutableList<Card>? = groups.get(fold(c.label))
                if (group!!.size == 1) {
                    kept.add(c)
                    continue
                }
                var winner: Card? = null
                for (g: Card in group) {
                    if (g.pending()) continue
                    if (winner == null || olderDecision(g, winner, records)) winner = g
                }
                if (winner === c) kept.add(c)
            }
            return kept
        }

        /** True when a's record was made before b's (tie: smaller package name). */
        @JvmStatic
        private fun olderDecision(a: Card, b: Card, records: MutableMap<String, Record>): Boolean {
            val ra: Record? = records.get(a.pkg)
            val rb: Record? = records.get(b.pkg)
            val fa: Long = if (ra != null) ra.firstSeen else Long.MAX_VALUE
            val fb: Long = if (rb != null) rb.firstSeen else Long.MAX_VALUE
            if (fa != fb) return fa < fb
            return a.pkg.compareTo(b.pkg) < 0
        }

        @Throws(Exception::class)
        @JvmStatic
        private fun read(
            ctx: Context,
            pm: PackageManager,
            ri: ResolveInfo,
            tiles: MutableSet<String>,
            names: MutableMap<String, MutableSet<String>>,
            uiNames: MutableSet<String>,
            hidden: MutableSet<String>,
            seen: MutableSet<String>,
            records: MutableMap<String, Record>,
        ): Card {
            val ai: ActivityInfo? = ri.activityInfo
            if (ai == null) throw CardException("not an activity")
            val pkg: String = ai.packageName
            if (pkg.equals(ctx.getPackageName())) throw CardException("the launcher itself")
            if (hidden.contains(pkg)) throw CardException("listed in hidden_apps")
            if (seen.contains(pkg))
                throw CardException("declares a second card; one per package is read")
            if (!ai.exported || !ai.enabled || !ai.applicationInfo.enabled) {
                throw CardException("card activity is not exported and enabled")
            }
            val component: ComponentName = ComponentName(pkg, ai.name)
            if (!tiles.contains(component.flattenToString())) {
                throw CardException("card activity has no LEANBACK_LAUNCHER intent filter")
            }

            val xml: XmlResourceParser? = ai.loadXmlMetaData(pm, META_DATA)
            if (xml == null)
                throw CardException(
                    "no <meta-data android:name=\"" + META_DATA + "\" android:resource=...>"
                )
            var d: Declared
            try {
                d = parse(xml)
            } finally {
                xml.close()
            }
            if (d.spec != SPEC_SUPPORTED)
                throw CardException(
                    "spec " +
                        d.spec +
                        " is not supported (this launcher reads spec " +
                        SPEC_SUPPORTED +
                        ")"
                )

            val digest: String = digest(pm, pkg)
            val folded: String = fold(d.label)
            val r: Record? = records.get(pkg)
            var state: State
            if (r == null) state = State.NEW
            else if (!r.digest.equals(digest)) state = State.RESIGNED
            else if (!r.label.equals(folded)) state = State.RELABELLED
            // the owner said yes to another name
            else state = if (DECISION_SHOW.equals(r.decision)) State.SHOWN else State.HIDDEN
            val pending: Boolean =
                state === State.NEW || state === State.RESIGNED || state === State.RELABELLED

            // Reserved words are policy and always apply. Name collisions only matter while the
            // prompt is
            // due: they stop a newcomer from borrowing a name, and never undo a decision the owner
            // made.
            // A decided card that changes its label becomes pending again (RELABELLED), so it
            // cannot take
            // another app's name on an update either.
            if (isReserved(folded, uiNames))
                throw CardException("label '" + d.label + "' is reserved")
            if (pending && isTaken(folded, pkg, names))
                throw CardException("label '" + d.label + "' is the name of another installed app")
            val appLabel: String = cleanLabel(ai.applicationInfo.loadLabel(pm).toString(), pkg)
            if (pending && isTaken(fold(appLabel), pkg, names))
                throw CardException(
                    "app label '" + appLabel + "' is the name of another installed app"
                )

            return Card(pkg, component, d.label, appLabel, d.caption, d.accent, digest, state)
        }

        @JvmStatic
        private fun addName(
            names: MutableMap<String, MutableSet<String>>,
            label: String,
            pkg: String,
        ) {
            val key: String = fold(label)
            if (key.isEmpty()) return
            var pkgs: MutableSet<String>? = names.get(key)
            if (pkgs == null) {
                pkgs = HashSet()
                names[key] = pkgs
            }
            pkgs!!.add(pkg)
        }

        /** The launcher's own UI names in the TV's language, folded. */
        @JvmStatic
        private fun uiNames(res: Resources): MutableSet<String> {
            val ids: IntArray =
                intArrayOf(
                    R.string.app_name,
                    R.string.settings,
                    R.string.inputs,
                    R.string.choose_input,
                    R.string.wifi,
                    R.string.live_tv,
                    R.string.home_settings,
                    R.string.app_library,
                    R.string.dream_name,
                )
            val out: MutableSet<String> = HashSet()
            for (id: Int in ids) out.add(fold(res.getString(id)))
            return out
        }

        /** Shown cards in the order they take on screen: by label, at most {@link #MAX_SHOWN}. */
        @JvmStatic
        internal fun shown(cards: MutableList<Card>): MutableList<Card> {
            val out: MutableList<Card> = ArrayList()
            for (c: Card in cards) if (c.state === State.SHOWN) out.add(c)
            Collections.sort(out, Cards::byLabel)
            return if (out.size > MAX_SHOWN) ArrayList(out.subList(0, MAX_SHOWN)) else out
        }

        /**
         * The card whose prompt is due next, or null. Package order, so repeated prompts come in
         * one order.
         */
        @JvmStatic
        internal fun firstPending(cards: MutableList<Card>): Card? {
            var best: Card? = null
            for (c: Card in cards) {
                if (c.pending() && (best == null || c.pkg.compareTo(best.pkg) < 0)) best = c
            }
            return best
        }

        @JvmStatic
        internal fun byLabel(a: Card, b: Card): Int {
            val c: Int = a.label.compareTo(b.label, ignoreCase = true)
            return if (c != 0) c else a.pkg.compareTo(b.pkg)
        }

        /**
         * Reads one `<card spec="1" label=".." caption=".." accent="#RRGGBB"/>`. The document may
         * hold at most {@link #MAX_EVENTS} events and nest at most {@link #MAX_DEPTH} deep; child
         * elements and unknown attributes are ignored. Rejects, never guesses.
         */
        @Throws(Exception::class)
        @JvmStatic
        internal fun parse(p: XmlPullParser): Declared {
            var events: Int = 0
            var found: Declared? = null
            run {
                var type: Int = p.getEventType()
                while (type != XmlPullParser.END_DOCUMENT) {
                    if (++events > MAX_EVENTS)
                        throw CardException("more than " + MAX_EVENTS + " XML events")
                    if (type != XmlPullParser.START_TAG) {
                        type = p.next()
                        continue
                    }
                    if (p.getDepth() > MAX_DEPTH)
                        throw CardException("XML nested deeper than " + MAX_DEPTH)
                    if (p.getDepth() != 1) {
                        type = p.next()
                        continue
                    }
                    if (found != null) throw CardException("more than one root element")
                    val name: String = p.getName()
                    if (!"card".equals(name))
                        throw CardException("root element is <" + name + ">, expected <card>")
                    found = readCard(p)
                    type = p.next()
                }
            }
            if (found == null) throw CardException("no <card> element")
            return found
        }

        @Throws(Exception::class)
        @JvmStatic
        private fun readCard(p: XmlPullParser): Declared {
            val count: Int = p.getAttributeCount()
            if (count > MAX_ATTRIBUTES)
                throw CardException("more than " + MAX_ATTRIBUTES + " attributes on <card>")
            var spec: String? = null
            var label: String? = null
            var caption: String? = null
            var accent: String? = null
            run {
                for (i in (0) until (count)) {
                    val ns: String? = p.getAttributeNamespace(i)
                    if (ns != null && !ns.isEmpty()) continue
                    val name: String? = p.getAttributeName(i)
                    if (name == null || name.length > 8) continue
                    when (name) {
                        "spec" -> {
                            spec = p.getAttributeValue(i)
                        }
                        "label" -> {
                            label = p.getAttributeValue(i)
                        }
                        "caption" -> {
                            caption = p.getAttributeValue(i)
                        }
                        "accent" -> {
                            accent = p.getAttributeValue(i)
                        }
                        else -> {}
                    }
                }
            }
            // Lengths first, before any pattern or comparison touches the value.
            // The compiler stores spec="1" as an integer; the parser hands it back as the decimal
            // text "1".
            if (spec == null || spec.isEmpty() || spec.length > 3 || !isDigits(spec))
                throw CardException("spec is missing or not a small integer")
            var reason: String? = checkLabel(label)
            if (reason != null) throw CardException(reason)
            reason = checkCaption(caption)
            if (reason != null) throw CardException(reason)
            var colour: Int = 0
            if (accent != null && !accent.isEmpty()) {
                if (isReference(accent))
                    throw CardException("accent is a resource reference; write #RRGGBB itself")
                colour = parseAccent(accent)
                if (colour == 0) throw CardException("accent is not #RRGGBB")
            }
            return Declared(
                Integer.parseInt(spec),
                label!!,
                if (caption == null || caption.isEmpty()) null else caption,
                colour,
            )
        }

        /** Null when the label is acceptable, else the reason. */
        @JvmStatic
        internal fun checkLabel(label: String?): String? {
            if (label == null || label.isEmpty()) return "label is missing"
            if (label.length > LABEL_MAX) return "label is longer than " + LABEL_MAX + " characters"
            if (isReference(label)) return "label is a resource reference; write the text itself"
            if (!isText(label)) return "label has characters outside A-Z a-z 0-9 space . & + ' -"
            if (label.get(0) == ' ' || label.get(label.length - 1) == ' ')
                return "label starts or ends with a space"
            if (fold(label).isEmpty()) return "label has no letter or digit"
            return null
        }

        /** Null when the caption is acceptable (absent counts as acceptable), else the reason. */
        @JvmStatic
        internal fun checkCaption(caption: String?): String? {
            if (caption == null || caption.isEmpty()) return null
            if (caption.length > CAPTION_MAX)
                return "caption is longer than " + CAPTION_MAX + " characters"
            if (isReference(caption))
                return "caption is a resource reference; write the text itself"
            if (!isText(caption))
                return "caption has characters outside A-Z a-z 0-9 space . & + ' -"
            if (caption.get(0) == ' ' || caption.get(caption.length - 1) == ' ')
                return "caption starts or ends with a space"
            val folded: String = fold(caption)
            for (word: String in RESERVED_ANYWHERE) if (folded.contains(word))
                return "caption claims endorsement ('" + word + "')"
            return null
        }

        /**
         * An app's own label as the prompt shows it: control, format (bidi overrides, zero width
         * joiners), line and paragraph separator characters become spaces, runs of spaces collapse,
         * at most 40 characters (never cutting a surrogate pair), the fallback (package name) when
         * nothing is left.
         */
        @JvmStatic
        internal fun cleanLabel(s: String?, fallback: String): String {
            if (s == null) return fallback
            val b: StringBuilder = StringBuilder(Math.min(s.length, 48))
            var space: Boolean = true
            // leading spaces are dropped too
            run {
                var i = 0
                while (i < s.length) {
                    val c: Char = s[i++]
                    val type: Int = Character.getType(c)
                    val blank: Boolean =
                        c == ' ' ||
                            Character.isISOControl(c) ||
                            Character.isWhitespace(c) ||
                            type == Character.FORMAT.toInt() ||
                            type == Character.LINE_SEPARATOR.toInt() ||
                            type == Character.PARAGRAPH_SEPARATOR.toInt() ||
                            type == Character.SPACE_SEPARATOR.toInt()
                    if (blank) {
                        if (!space) b.append(' ')
                        space = true
                        continue
                    }
                    val pair: Boolean =
                        Character.isHighSurrogate(c) &&
                            i < s.length &&
                            Character.isLowSurrogate(s.get(i))
                    if (b.length + (if (pair) 2 else 1) > 40) break
                    b.append(c)
                    if (pair) b.append(s[i++])
                    space = false
                }
            }
            val out: String = b.toString().trim()
            return if (out.isEmpty()) fallback else out
        }

        /**
         * A compiled `@string/x` or `?attr/x` reference: the resource compiler stores it as an id
         * and the parser hands back "@2131..." or "?2130...". Spec 1 takes literal text only.
         */
        @JvmStatic
        internal fun isReference(value: String): Boolean {
            return value.startsWith("@") || value.startsWith("?")
        }

        /**
         * Lower case with everything but ASCII letters and digits removed: the form every name
         * comparison uses.
         */
        @JvmStatic
        internal fun fold(s: String?): String {
            if (s == null) return ""
            val b: StringBuilder = StringBuilder(s.length)
            run {
                var i: Int = 0
                while (i < s.length) {
                    val c: Char = Character.toLowerCase(s.get(i))
                    if (
                        (c.toInt() >= 'a'.toInt() && c.toInt() <= 'z'.toInt()) ||
                            (c.toInt() >= '0'.toInt() && c.toInt() <= '9'.toInt())
                    )
                        b.append(c)
                    i++
                }
            }
            return b.toString()
        }

        /**
         * True when a folded label claims endorsement or a name the launcher's UI uses (uiNames are
         * folded too).
         */
        @JvmStatic
        internal fun isReserved(folded: String, uiNames: MutableSet<String>): Boolean {
            if (folded.isEmpty()) return true
            for (word: String in RESERVED_ANYWHERE) if (folded.contains(word)) return true
            if (folded.startsWith(RESERVED_PREFIX)) return true
            return RESERVED_EXACT.contains(folded) || uiNames.contains(folded)
        }

        /** True when another package than pkg already uses this folded name. */
        @JvmStatic
        internal fun isTaken(
            folded: String,
            pkg: String,
            names: MutableMap<String, MutableSet<String>>,
        ): Boolean {
            val pkgs: MutableSet<String>? = names.get(folded)
            if (pkgs == null) return false
            for (p: String in pkgs) if (!p.equals(pkg)) return true
            return false
        }

        /**
         * Opaque ARGB for `#RRGGBB` (or the compiled `#AARRGGBB` form, alpha dropped), 0 when it is
         * anything else.
         */
        @JvmStatic
        internal fun parseAccent(s: String?): Int {
            if (s == null || (s.length != 7 && s.length != 9) || s.get(0) != '#') return 0
            val hex: String = s.substring(1)
            if (!isHex(hex, false)) return 0
            // `#RRGGBB` as written, or `#AARRGGBB` as the resource compiler stores a colour
            // attribute (it
            // compiles `#E8A33D` to the colour value and the parser hands back `#ffe8a33d`). The
            // alpha is dropped.
            return 0xFF000000.toInt() or Integer.parseInt(hex.substring(hex.length - 6), 16)
        }

        /** Every character is an ASCII letter, digit, space or one of {@link #TEXT_PUNCTUATION}. */
        @JvmStatic
        internal fun isText(s: String): Boolean {
            run {
                var i: Int = 0
                while (i < s.length) {
                    val c: Char = s.get(i)
                    val ok: Boolean =
                        (c.toInt() >= 'A'.toInt() && c.toInt() <= 'Z'.toInt()) ||
                            (c.toInt() >= 'a'.toInt() && c.toInt() <= 'z'.toInt()) ||
                            (c.toInt() >= '0'.toInt() && c.toInt() <= '9'.toInt()) ||
                            c == ' ' ||
                            TEXT_PUNCTUATION.indexOf(c) >= 0
                    if (!ok) return false
                    i++
                }
            }
            return true
        }

        @JvmStatic
        internal fun isDigits(s: String): Boolean {
            if (s.isEmpty()) return false
            run {
                var i: Int = 0
                while (i < s.length) {
                    val c: Char = s.get(i)
                    if (c.toInt() < '0'.toInt() || c.toInt() > '9'.toInt()) return false
                    i++
                }
            }
            return true
        }

        /**
         * Hex digits; lower case only when lowerOnly (the decision file keeps digests lower case).
         */
        @JvmStatic
        internal fun isHex(s: String, lowerOnly: Boolean): Boolean {
            if (s.isEmpty()) return false
            run {
                var i: Int = 0
                while (i < s.length) {
                    val c: Char = s.get(i)
                    val ok: Boolean =
                        (c.toInt() >= '0'.toInt() && c.toInt() <= '9'.toInt()) ||
                            (c.toInt() >= 'a'.toInt() && c.toInt() <= 'f'.toInt()) ||
                            (!lowerOnly && c.toInt() >= 'A'.toInt() && c.toInt() <= 'F'.toInt())
                    if (!ok) return false
                    i++
                }
            }
            return true
        }

        /**
         * A Java style package name: two or more dot separated segments, each a letter then
         * letters, digits or _.
         */
        @JvmStatic
        internal fun isPackageName(s: String?): Boolean {
            if (s == null || s.isEmpty() || s.length > 255) return false
            var segments: Int = 0
            var i: Int = 0
            while (i < s.length) {
                var c: Char = s.get(i)
                if (
                    !((c.toInt() >= 'A'.toInt() && c.toInt() <= 'Z'.toInt()) ||
                        (c.toInt() >= 'a'.toInt() && c.toInt() <= 'z'.toInt()))
                )
                    return false
                i++
                while (i < s.length && s.get(i) != '.') {
                    c = s.get(i)
                    if (
                        !((c.toInt() >= 'A'.toInt() && c.toInt() <= 'Z'.toInt()) ||
                            (c.toInt() >= 'a'.toInt() && c.toInt() <= 'z'.toInt()) ||
                            (c.toInt() >= '0'.toInt() && c.toInt() <= '9'.toInt()) ||
                            c == '_')
                    )
                        return false
                    i++
                }
                segments++
                if (i < s.length) i++
                // skip the dot; a trailing dot leaves an empty segment below
                else break
                if (i == s.length) return false
            }
            return segments >= 2
        }

        @JvmStatic
        internal fun isDigest(s: String?): Boolean {
            return s != null && s.length == 64 && isHex(s, true)
        }

        /** A label exactly as {@link #fold} writes it: 1 to LABEL_MAX characters from a-z 0-9. */
        @JvmStatic
        internal fun isFolded(s: String?): Boolean {
            if (s == null || s.isEmpty() || s.length > LABEL_MAX) return false
            run {
                var i: Int = 0
                while (i < s.length) {
                    val c: Char = s.get(i)
                    if (
                        !((c.toInt() >= 'a'.toInt() && c.toInt() <= 'z'.toInt()) ||
                            (c.toInt() >= '0'.toInt() && c.toInt() <= '9'.toInt()))
                    )
                        return false
                    i++
                }
            }
            return true
        }

        @JvmStatic
        internal fun hex(bytes: ByteArray): String {
            val digits: CharArray = "0123456789abcdef".toCharArray()
            val out: CharArray = CharArray(bytes.size * 2)
            run {
                var i: Int = 0
                while (i < bytes.size) {
                    out[i * 2] = digits[((bytes[i]).toInt() shr 4) and 0xF]
                    out[i * 2 + 1] = digits[(bytes[i]).toInt() and 0xF]
                    i++
                }
            }
            return String(out)
        }

        /**
         * The first 12 hex characters in groups of four, as shown on the prompt: "7f3a 91c0 b2e4".
         */
        @JvmStatic
        internal fun shortDigest(digest: String): String {
            return grouped(if (digest.length >= 12) digest.substring(0, 12) else digest, 3)
        }

        /**
         * The whole digest in groups of four, eight groups per line, as shown in the Module cards
         * list.
         */
        @JvmStatic
        internal fun longDigest(digest: String): String {
            return grouped(digest, 8)
        }

        @JvmStatic
        private fun grouped(hex: String, groupsPerLine: Int): String {
            val b: StringBuilder = StringBuilder(hex.length + hex.length / 4 + 2)
            run {
                var i: Int = 0
                while (i < hex.length) {
                    if (i > 0) b.append(if (i / 4 % groupsPerLine == 0) '\n' else ' ')
                    b.append(hex, i, Math.min(hex.length, i + 4))
                    i += 4
                }
            }
            return b.toString()
        }

        /**
         * SHA-256 of the DER certificate of the package's one signer: the value apksigner verify
         * (with print-certs) prints as the certificate SHA-256 digest. A package with more than one
         * signer is rejected, because the order of its certificates is not defined.
         */
        @Throws(Exception::class)
        @JvmStatic
        @SuppressWarnings("deprecation")
        internal fun digest(pm: PackageManager, pkg: String): String {
            val sigs: Array<Signature>?
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val pi: PackageInfo =
                    pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
                val info: SigningInfo? = pi.signingInfo
                if (info == null) throw CardException("package has no signing certificate")
                if (info.hasMultipleSigners())
                    throw CardException("package has more than one signer")
                sigs = info.getApkContentsSigners()
            } else {
                val pi: PackageInfo = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES)
                sigs = pi.signatures
            }
            if (sigs == null || sigs.size != 1) {
                throw CardException(
                    "package has " +
                        (if (sigs == null) 0 else sigs.size) +
                        " signing certificates, expected one"
                )
            }
            return hex(MessageDigest.getInstance("SHA-256").digest(sigs[0].toByteArray()))
        }

        @JvmStatic
        internal fun storeFile(ctx: Context): File {
            return File(ctx.getFilesDir(), STORE_FILE)
        }

        /**
         * The records in cards.json, or an empty map. A file that does not decode is moved aside to
         * cards.json.bad (kept, not deleted) and the launcher continues as if no decision had been
         * made.
         */
        @JvmStatic
        internal fun load(file: File): MutableMap<String, Record> {
            if (!file.exists()) return TreeMap()
            var text: String
            try {
                text = String(AtomicFile(file).readFully(), StandardCharsets.UTF_8)
            } catch (e: IOException) {
                Log.w(TAG, "cannot read " + file.getName() + ": " + e)
                return TreeMap()
            }
            val records: MutableMap<String, Record>? = decode(text)
            if (records == null) {
                Log.w(TAG, file.getName() + " is not valid; moved to " + STORE_FILE + ".bad")
                quarantine(file)
                return TreeMap()
            }
            return records
        }

        /** Writes the records atomically. False (and a log line) when the write failed. */
        @JvmStatic
        internal fun save(file: File, records: MutableMap<String, Record>): Boolean {
            val af: AtomicFile = AtomicFile(file)
            var out: FileOutputStream? = null
            try {
                out = af.startWrite()
                out.write(encode(records).toByteArray(StandardCharsets.UTF_8))
                af.finishWrite(out)
                return true
            } catch (e: IOException) {
                Log.w(TAG, "cannot write " + file.getName() + ": " + e)
                if (out != null) af.failWrite(out)
                return false
            }
        }

        /**
         * Records the owner's decision for the card's package under its current signer and saves.
         */
        @JvmStatic
        internal fun decide(file: File, card: Card, show: Boolean): Boolean {
            val records: MutableMap<String, Record> = load(file)
            val old: Record? = records.get(card.pkg)
            val now: Long = System.currentTimeMillis()
            val firstSeen: Long =
                if (old != null && old.digest.equals(card.digest)) old.firstSeen else now
            records.put(
                card.pkg,
                Record(
                    card.pkg,
                    card.digest,
                    fold(card.label),
                    if (show) DECISION_SHOW else DECISION_HIDE,
                    firstSeen,
                    now,
                ),
            )
            return save(file, records)
        }

        /**
         * Moves a bad decision file to `<name>.bad`, replacing an older .bad. Returns true when the
         * file is out of the way.
         */
        @JvmStatic
        internal fun quarantine(file: File): Boolean {
            val bad: File = File(file.getParentFile(), file.getName() + ".bad")
            if (bad.exists() && !bad.delete()) return false
            return file.renameTo(bad) || file.delete()
        }

        private val HEADER: String = "{\"version\":2,\"records\":["

        private val FOOTER: String = "]}"

        private val F_PACKAGE: String = "{\"package\":\""

        private val F_DIGEST: String = "\",\"signer_sha256\":\""

        private val F_LABEL: String = "\",\"label\":\""

        private val F_DECISION: String = "\",\"decision\":\""

        private val F_FIRST_SEEN: String = "\",\"first_seen\":"

        private val F_DECIDED_AT: String = ",\"decided_at\":"

        /**
         * cards.json: one record per line, in the exact layout {@link #encode} writes. Anything
         * else, including more than {@link #MAX_RECORDS} records or a package listed twice, is
         * invalid (null).
         */
        @JvmStatic
        internal fun decode(text: String?): MutableMap<String, Record>? {
            if (text == null || text.length > 64 * 1024) return null
            val lines: MutableList<String> = ArrayList()
            var start: Int = 0
            run {
                var i: Int = 0
                while (i <= text.length) {
                    if (i == text.length || text.get(i) == '\n') {
                        lines.add(text.substring(start, i))
                        start = i + 1
                    }
                    i++
                }
            }
            if (lines.size < 2 || !lines.get(0).equals(HEADER)) return null
            var last: Int = lines.size - 1
            if (lines.get(last).isEmpty()) last -= 1
            // a trailing newline is fine
            if (last < 1 || !lines.get(last).equals(FOOTER)) return null
            val count: Int = last - 1
            if (count > MAX_RECORDS) return null
            val out: MutableMap<String, Record> = TreeMap()
            run {
                var i: Int = 1
                while (i < last) {
                    var line: String = lines.get(i)
                    val lastRecord: Boolean = i == last - 1
                    if (!lastRecord) {
                        if (!line.endsWith(",")) return null
                        line = line.substring(0, line.length - 1)
                    }
                    val r: Record? = decodeRecord(line)
                    if (r == null || out.containsKey(r.pkg)) return null
                    out.put(r.pkg, r)
                    i++
                }
            }
            return out
        }

        /** One record line, or null when it is not exactly what {@link #encode} writes. */
        @JvmStatic
        internal fun decodeRecord(line: String): Record? {
            val at: IntArray = intArrayOf(0)
            if (!take(line, at, F_PACKAGE)) return null
            val pkg: String? = until(line, at, '"')
            if (pkg == null || !isPackageName(pkg) || !take(line, at, F_DIGEST)) return null
            val digest: String? = until(line, at, '"')
            if (digest == null || !isDigest(digest) || !take(line, at, F_LABEL)) return null
            val label: String? = until(line, at, '"')
            if (label == null || !isFolded(label) || !take(line, at, F_DECISION)) return null
            val decision: String? = until(line, at, '"')
            if (
                decision == null ||
                    !(DECISION_SHOW.equals(decision) || DECISION_HIDE.equals(decision))
            )
                return null
            if (!take(line, at, F_FIRST_SEEN)) return null
            val firstSeen: String? = until(line, at, ',')
            if (firstSeen == null || firstSeen.length > 18 || !isDigits(firstSeen)) return null
            if (!take(line, at, F_DECIDED_AT)) return null
            val decidedAt: String? = until(line, at, '}')
            if (decidedAt == null || decidedAt.length > 18 || !isDigits(decidedAt)) return null
            if (!take(line, at, "}") || at[0] != line.length) return null
            return Record(
                pkg,
                digest,
                label,
                decision,
                java.lang.Long.parseLong(firstSeen),
                java.lang.Long.parseLong(decidedAt),
            )
        }

        /** Consumes the literal at the cursor, or returns false. */
        @JvmStatic
        private fun take(s: String, at: IntArray, literal: String): Boolean {
            if (!s.startsWith(literal, at[0])) return false
            at[0] += literal.length
            return true
        }

        /**
         * The text from the cursor up to the next stop character, which stays for the next literal;
         * null when there is none.
         */
        @JvmStatic
        private fun until(s: String, at: IntArray, stop: Char): String? {
            val end: Int = s.indexOf(stop, at[0])
            if (end < 0) return null
            val out: String = s.substring(at[0], end)
            at[0] = end
            return out
        }

        /**
         * The decision file text for these records, by package; the oldest decisions are dropped
         * beyond {@link #MAX_RECORDS}.
         */
        @JvmStatic
        internal fun encode(records: MutableMap<String, Record>): String {
            var list: MutableList<Record> = ArrayList(records.values)
            if (list.size > MAX_RECORDS) {
                Collections.sort(list, { a, b -> java.lang.Long.compare(b.decidedAt, a.decidedAt) })
                list = ArrayList(list.subList(0, MAX_RECORDS))
            }
            Collections.sort(list, { a, b -> a.pkg.compareTo(b.pkg) })
            val b: StringBuilder = StringBuilder(HEADER).append('\n')
            run {
                var i: Int = 0
                while (i < list.size) {
                    val r: Record = list.get(i)
                    // Every field is validated before it gets here, so no JSON escaping is ever
                    // needed.
                    if (
                        !isPackageName(r.pkg) ||
                            !isDigest(r.digest) ||
                            !isFolded(r.label) ||
                            !(DECISION_SHOW.equals(r.decision) ||
                                DECISION_HIDE.equals(r.decision)) ||
                            r.firstSeen < 0 ||
                            r.decidedAt < 0
                    ) {
                        throw IllegalArgumentException("record for " + r.pkg + " is not valid")
                    }
                    b.append(F_PACKAGE)
                        .append(r.pkg)
                        .append(F_DIGEST)
                        .append(r.digest)
                        .append(F_LABEL)
                        .append(r.label)
                        .append(F_DECISION)
                        .append(r.decision)
                        .append(F_FIRST_SEEN)
                        .append(r.firstSeen)
                        .append(F_DECIDED_AT)
                        .append(r.decidedAt)
                        .append('}')
                    if (i < list.size - 1) b.append(',')
                    b.append('\n')
                    i++
                }
            }
            return b.append(FOOTER).append('\n').toString()
        }

        /** The folded forms of the English UI names, for callers without resources (tests). */
        @JvmStatic
        internal fun englishUiNames(): MutableSet<String> {
            return HashSet(
                Arrays.asList(
                    fold("Home"),
                    fold("Settings"),
                    fold("Inputs"),
                    fold("Wi-Fi"),
                    fold("Live TV"),
                    fold("Default home"),
                    fold("Clock"),
                )
            )
        }

        private var selfChecked: Boolean = false

        /**
         * Debuggable builds only, once per process: runs the validators and the decision file codec
         * on fixed input and logs "self-check ok" or what differs, so a device run shows at once
         * whether this class behaves on the TV's runtime the way the JVM tests say it does.
         */
        @JvmStatic
        internal fun selfCheck() {
            if (selfChecked) return
            selfChecked = true
            val bad: MutableList<String> = ArrayList()
            if (checkLabel("Retro") != null) bad.add("label Retro rejected")
            if (checkLabel("Verified\u202E") == null) bad.add("control character accepted")
            if (checkCaption("NES games") != null) bad.add("caption rejected")
            if (
                parseAccent("#E8A33D") != 0xFFE8A33D.toInt() ||
                    parseAccent("#ffe8a33d") != 0xFFE8A33D.toInt()
            )
                bad.add("accent")
            if (!"livetv".equals(fold("Live TV")) || !isReserved("hdmi2", englishUiNames()))
                bad.add("fold or reserved")
            if (!"Netflix".equals(cleanLabel("Netflix\u202E\n", "x"))) bad.add("cleanLabel")
            if (!isPackageName("io.example.a") || isPackageName("example")) bad.add("package name")
            val one: MutableMap<String, Record> = TreeMap()
            val digest: String = hex(ByteArray(32))
            one.put("io.example.a", Record("io.example.a", digest, "a", DECISION_SHOW, 1, 2))
            val back: MutableMap<String, Record>? = decode(encode(one))
            if (
                back == null || back.size != 1 || back.get("io.example.a")!!.decidedAt != 2.toLong()
            )
                bad.add("store round trip")
            if (decode("{}") != null) bad.add("bad store accepted")
            Log.w(TAG, if (bad.isEmpty()) "self-check ok" else "self-check FAILED: " + bad)
        }
    }
}
