import java.util.jar.Attributes
import sbt.Package.ManifestAttributes
import sbt.io.Path.rebase

libraryDependencies ++= Seq(
  "org.apache.commons"   % "commons-fileupload2-core"  % "2.0.0-M5",
  "org.apache.commons"   % "commons-fileupload2-javax" % "2.0.0-M5",
  "commons-io"           % "commons-io"                % "2.22.0",
  "com.google.guava"     % "guava"                     % "33.7.2-jre",
  "org.antlr"            % "ST4"                       % "4.3.4",
  "com.google.code.gson" % "gson"                      % "2.15.0",
  "org.slf4j"            % "jcl-over-slf4j"            % "2.0.20",
  "commons-io"           % "commons-io"                % "2.22.0",
  log4j,
  log4jCore,
  log4jSlf4jImpl,
  "commons-daemon" % "commons-daemon" % "1.6.1",
  "commons-codec"  % "commons-codec"  % "1.23.0",
  jacksonDataBind,
  jacksonDataFormatYaml
)

(assembly / assemblyMergeStrategy) := {
  case "module-info.class" => MergeStrategy.discard
  case x                   =>
    val oldStrategy = (assembly / assemblyMergeStrategy).value
    oldStrategy(x)
}

(assembly / assemblyOption) := (assembly / assemblyOption).value.withIncludeScala(false)

packageOptions += ManifestAttributes(Attributes.Name.CLASS_PATH -> ".")

// Pull in jQuery and jQuery UI for the upgrade manager.
// Copied with their subfolders: jQuery's builds, and the smoothness theme with its images.
lazy val jqueryVendorDirs = Seq(
  "jquery/dist",
  "jquery-ui/dist/themes/smoothness"
)

// Top level only: the jQuery UI bundle, without the other themes under dist/themes.
lazy val jqueryVendorTopLevelDirs = Seq("jquery-ui/dist")

Compile / resourceGenerators += Def.task {
  val baseDir = baseDirectory.value
  val modules = baseDir / "node_modules"
  val webOut  = (Compile / resourceManaged).value / "web/vendor"
  val assets  = "*.min.js" | "*.min.css" | "*.png"

  Common.nodeInstall(baseDir)

  val vendorFiles = jqueryVendorDirs.flatMap(dir => ((modules / dir) ** assets).get) ++
    jqueryVendorTopLevelDirs.flatMap(dir => ((modules / dir) * assets).get)

  val filesToCopy = vendorFiles.pair(rebase(modules, webOut))
  IO.copy(filesToCopy).toSeq
}.taskValue

clean := {
  clean.value
  Common.nodeScript("clean", baseDirectory.value)
}
