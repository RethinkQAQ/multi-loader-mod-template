The Access Widener lexer, parser, and Access Transformer conversion model in
`com.rethinkqaq.gradle.aw2at` are adapted from Fletching Table 0.1.0-alpha.22
by KikuGie. Upstream source artifact:

`https://maven.kikugie.dev/releases/dev/kikugie/fletching-table/0.1.0-alpha.22/fletching-table-0.1.0-alpha.22-sources.jar`

SHA-256: `EEA5DDC575B8374BE9A51BC35E7308103809E1393E41987ACC3610207720EFE1`

The generated lexer and parser/conversion sources are licensed under the MIT
License in this directory. The local facade is project code; it only adapts
the `official` header token for the upstream parser and does not remap AW names.
Local fixes correct extendable class visibility, avoid member key collisions,
and reject incomplete or invalid JVM method descriptors.
