package com.mowtiie.spinebound.data.importer

interface ScanScheduler {
    // afterRunning queues another scan behind one already in progress, which may have missed a new folder.
    fun schedule(afterRunning: Boolean)

    // Scans if the app has not since it started, to finish what an ended process left.
    fun resume()

    // Runs a scan, after any already in progress, and returns when it has finished.
    suspend fun scanAndAwait()
}
