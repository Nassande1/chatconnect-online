# ChatConnect online messaging + timeline staging

Isolated copy based on `work/chatconnect_online_discovery/android-app`; original project and offline apps unchanged. Integrates staged messaging repository, timeline repository/activity and warning-labelled Home launch buttons. Messaging screen accepts an already accepted conversation ID; request creation/acceptance and conversation setup remain unavailable.

`firestore.rules` is an un-deployed merge of messaging, timeline and existing discovery rules, keeping discovery explicit opt-in and the final default-deny catch-all. No Firebase deployment, writes or live use performed.

Static contract checks pass for the messaging repository and timeline source; the discovery suite also passes. The merged rules were inspected for one rules wrapper, all three feature blocks, opt-in and final default-deny. The manifest parses as XML. Android compilation was attempted but blocked before Gradle startup because this sandbox has no Java/JAVA_HOME. Emulator rules tests and device/live Firebase tests were not run. Existing Google Services config points at the prior project; do not treat as production-ready.
