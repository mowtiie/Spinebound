package com.mowtiie.spinebound.fake

import com.mowtiie.spinebound.data.importer.ImportKeepAlive

class FakeImportKeepAlive : ImportKeepAlive {
    var starts = 0

    override fun start() {
        starts++
    }
}
