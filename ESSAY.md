# FermApp: essay

<!-- TO DO before submitting: replace the two [bracketed] paragraphs with your own words, then delete this line. Keep the whole essay at about 300 words. -->

**About me.** [Who you are: your name, where you study and what. About 35 words.]

**Coding experience and hobbies.** [How you started programming, what you built before, how long you have used Kotlin, and hobbies if they relate to the project, for example farming in your family. About 60 words.]

**The idea.** Small and mid-sized farms still plan their season on paper and in their heads: which crop goes on which parcel, when to sow, spray or irrigate, what a hectare really costs and whether it earns anything. FermApp puts that in one app. The farm's parcels sit on a satellite map; field work and irrigation run live, with progress and finish times worked out from each machine's width, speed and efficiency; and an agronomy copilot answers questions such as "what should I sow next year?" from the farm's own data, then turns its advice into tasks. The copilot works on the device, so it still helps in a field with no signal.

**Technologies.** FermApp is written entirely in Kotlin. One Kotlin Multiplatform code base runs on Android and on the desktop: the screens are Compose Multiplatform, and the agronomic rules, economics, rotation and copilot engine live in a shared module covered by tests. About 95% of the app's code is shared; only maps, secure storage and files are platform code, behind expect/actual. Ktor talks to a Spring Boot server, also in Kotlin, with PostgreSQL, Flyway and Socket.IO for live updates. Offline changes wait in an outbox and sync when the phone is back online.
