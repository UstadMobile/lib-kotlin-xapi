# lib-kotlin-xapi

This library is a work-in-progress.

It provides:

* xAPI object [models](lib-xapi-core/src/commonMain/kotlin/org/openeel/lib/xapi/model) built using
  [Kotlin serialization](https://kotlinlang.org/docs/serialization.html) that follow the xAPI 1.0.3
  specification.
* Type safe Kotlin interfaces for xAPI resources (statements, activity profile, state, and agent profile)
  as per the xAPI specification.
* Implementations of the Kotlin interfaces:
  * [lib-xapi-http-client](lib-xapi-http-client) Simple KTOR http client implementation
  * [lib-xapi-roomdb](lib-xapi-roomdb) a 
    [Room Database](https://developer.android.com/training/data-storage/room) implementation that can
    store and retrieve xAPI data using an SQLite database. 
  * [lib-xapi-repository](lib-xapi-repository) an offline-first repository implementation backed by
    local and remote xAPI resources.
  * [lib-xapi-ktor-server](lib-xapi-ktor-server) KTOR server routing that can be used to run an 
    xAPI server.

