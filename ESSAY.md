# FermApp: essay

My name is Robert. I am currently studying at The Faculty of Electrical Engineering and Computer Science at Transilvania University of Brașov and Agronomy at The "Dunărea de Jos" University of Galați.

It goes without saying that nowadays coding represents a vital element behind technological innovation and modern daily life.
First of all, agriculture and programming require planning and continuous maintenance.
For instance, my passion for programming started in high school, at first with C++, Java, Python and C#. Moreover, in my spare time I often help my father in the fields. Hence, it led to the creation of FermApp, an application for managing farm activity.

Second of all, as farmers must constantly adjust their strategies, developers must continuously refine their code. For example, a prime illustration is "FermApp".Not only does this software map parcel data and track field work, but it also monitors critical  factors such as crop rotation, weather, and soil conditions. This data is further used by an "agronomy copilot" that analyzes agricultural inputs to answer crucial questions and can turn its suggestions into concrete tasks.

From a technical standpoint, the unpredictable physical demands of farming directly dictate the application’s software architecture. The project is 99.6% Kotlin. A single Kotlin Multiplatform application runs on Android and desktop, with screens built in Compose Multiplatform. About 95% of the app's code is shared between platforms, while maps, secure storage and files have platform-specific implementations. Furthermore, the app communicates through Ktor with a Spring Boot server, also written in Kotlin, which uses PostgreSQL, Flyway, Redis and Socket.IO and all changes that are made offline wait in an outbox and will be synchronized when the connection returns.

In conclusion, FermApp is my attempt to solve a problem I know first-hand and I intend to continue improving it as my knowledge grows.
