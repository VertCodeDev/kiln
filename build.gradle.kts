// Kiln: one config file in, a Java pack, a Bedrock pack and the files Geyser needs out.
group = "dev.vertcode.kiln"
version = (findProperty("version") as String?)?.takeIf { it != "unspecified" } ?: "0.1.0"
