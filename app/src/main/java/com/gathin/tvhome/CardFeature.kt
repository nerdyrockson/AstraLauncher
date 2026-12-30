package com.gathin.tvhome

import android.util.Log

/**
 * The guard around the module card feature: every call from the home screen into {@link Cards} goes
 * through {@link #run}. The first failure of any kind that is safe to catch (an exception, or the
 * class failing to load or initialise) is logged once and switches cards off for the rest of the
 * process, so Home keeps working exactly as with module_cards false. Out of memory and other
 * virtual machine errors are not caught.
 */
final internal class CardFeature {

    internal fun interface Step<T> {
        @Throws(Exception::class) fun run(): T
    }

    internal fun interface Reporter {
        fun failed(t: Throwable)
    }

    private constructor() {}

    companion object {
        private var broken: Boolean = false

        /**
         * Where the one failure line goes; tests replace it, since android.util.Log is not
         * available there.
         */
        @JvmField
        internal var reporter: Reporter = Reporter { t ->
            Log.w(Cards.TAG, "module cards switched off for this session: " + t)
        }

        /** True while the feature has not failed in this process. */
        @JvmStatic
        internal fun working(): Boolean {
            return !broken
        }

        /**
         * Runs one step and returns its value, or the fallback once the feature is off or the step
         * fails.
         */
        @JvmStatic
        internal fun <T> run(step: Step<T>, fallback: T): T {
            if (broken) return fallback
            try {
                return step.run()
            } catch (e: Exception) {
                // LinkageError covers ExceptionInInitializerError and NoClassDefFoundError: a
                // static
                // initialiser that throws on this device's runtime must not take the home screen
                // down.
                broken = true
                try {
                    reporter.failed(e)
                } catch (ignored: Exception) {}
                return fallback
            } catch (e: LinkageError) {
                // LinkageError covers ExceptionInInitializerError and NoClassDefFoundError: a
                // static
                // initialiser that throws on this device's runtime must not take the home screen
                // down.
                broken = true
                try {
                    reporter.failed(e)
                } catch (ignored: Exception) {}
                return fallback
            }
        }

        /** For tests only: forget a failure. */
        @JvmStatic
        internal fun reset() {
            broken = false
        }
    }
}
