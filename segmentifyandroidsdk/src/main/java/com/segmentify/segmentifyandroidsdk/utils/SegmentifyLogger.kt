package com.segmentify.segmentifyandroidsdk.utils

import android.util.Log
import com.segmentify.segmentifyandroidsdk.SegmentifyManager

class SegmentifyLogger {
    companion object {
        // Every SDK log goes through LogSanitizer, so payload logs never print
        // credentials, tokens or full user/device identifiers.
        fun printErrorLog(message:String){
            Log.e(Constant.segmentfyErrorLog, LogSanitizer.sanitize(message))
        }

        fun printSuccessLog(message:String){
            Log.d(Constant.segmentfySuccessLog, LogSanitizer.sanitize(message))
        }

        /** Printed only while SegmentifyManager.logStatus is on; [message] is not built otherwise. */
        internal fun printWhenLogVisible(message: () -> String) {
            if (SegmentifyManager.clientPreferences?.isLogVisible() == true) {
                printSuccessLog(message())
            }
        }
    }
}
