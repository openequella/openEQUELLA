import Path.{flat, rebase}
import _root_.io.circe.parser._

libraryDependencies += "org.mockito" % "mockito-core" % "5.24.0" % Test

lazy val adminConsoleJar = project in file("jarsrc")

langStrings := {
  val langDir = (Compile / resourceDirectory).value / "com/tle/core/i18n/service/impl"
  val bundle  =
    decode[Map[String, String]](IO.read(reactFrontEndLanguageBundle.value))
      .fold(throw _, identity)
  val pluginLangStrings = langStrings.value
  Seq(
    Common.loadLangProperties(langDir / "i18n-resource-centre.properties", "", "resource-centre"),
    Common.loadLangProperties(langDir / "i18n-admin-console.properties", "", "admin-console"),
    LangStrings("newui", xml = false, bundle)
  ) ++ pluginLangStrings
}

import org.apache.axis2.wsdl.WSDL2Java

Compile / sourceGenerators += Def.task {
  val gensrc      = (Compile / sourceManaged).value
  val equellaWSDL = baseDirectory.value / "EQUELLA.WS.wsdl"
  val contextWSDL = baseDirectory.value / "Context.WS.wsdl"

  WSDL2Java.main(
    Array(
      "-o",
      gensrc.getAbsolutePath,
      "-S",
      ".",
      "-d",
      "adb",
      "-p",
      "com.tle.core.connectors.blackboard.webservice",
      "-uri",
      equellaWSDL.getAbsolutePath
    )
  )
  WSDL2Java.main(
    Array(
      "-o",
      gensrc.getAbsolutePath,
      "-S",
      ".",
      "-d",
      "adb",
      "-p",
      "com.blackboard",
      "-uri",
      contextWSDL.getAbsolutePath
    )
  )
  (gensrc ** "*.java").get
}.taskValue

Compile / resourceGenerators += Def.task {
  val base = (Compile / resourceManaged).value
  IO.copy(Some(versionProperties.value -> base / "web/version.properties")).toSeq
}.taskValue

Compile / resourceGenerators += Def.task {
  val outJar  = (Compile / resourceManaged).value / "web/adminconsole.jar"
  val jarFile = (adminConsoleJar / assembly).value
  IO.copyFile(jarFile, outJar)
  Seq(outJar)
}.taskValue

Compile / resourceGenerators += Def.task {
  val baseSwagger = baseDirectory.value / "swaggerui"
  Common.nodeInstall(baseSwagger)
  Common.nodeScript("build", baseSwagger)
  val outDir = (Compile / resourceManaged).value / "web/apidocs"
  val bundle = baseSwagger / "target/bundle.js"
  val css    = baseSwagger / "node_modules/swagger-ui/dist/swagger-ui.css"
  IO.copy(Seq(bundle, css).pair(flat(outDir))).toSeq
}.taskValue

// Build the GraphiQL UI
Compile / resourceGenerators += Def.task {
  val baseGraphiQL = baseDirectory.value / "graphiql"
  Common.nodeInstall(baseGraphiQL)
  Common.nodeScript("build", baseGraphiQL)
  val outDir = (Compile / resourceManaged).value / "graphql-ui"
  IO.copyDirectory(baseGraphiQL / "dist", outDir)
  IO.listFiles(outDir).toSeq
}.taskValue

// Pull in the react-front-end
Compile / resourceGenerators += Def.task {
  val outDir = (Compile / resourceManaged).value
  val srcDir = buildReactFrontEnd.value
  IO.copy(
    (srcDir ** ("*.js" | "*.css" | "*.json" | "*.html" | "*.woff" | "*.woff2" | "*.png" | "*.jpg" | "*.jpeg"))
      .pair(rebase(srcDir, outDir))
  ).toSeq
}.taskValue

// Pull in the jQuery libraries.
lazy val jqueryVendorDirs = Seq(
  "jquery/dist",
  "select2/dist",
  "jquery-ui/dist/themes/smoothness",
  "jquery-ui/ui/i18n",
  "jquery.scrollto",
  "jquery-mousewheel"
)
// We only need prebuilt bundle which is present at root level and ignore themes/ subdirectory and it's files
lazy val jqueryVendorTopLevelDirs = Seq("jquery-ui/dist")

Compile / resourceGenerators += Def.task {
  val jqDir   = baseDirectory.value / "jquery"
  val modules = jqDir / "node_modules"
  val webOut  = (Compile / resourceManaged).value / "web"
  val assets  = "*.js" | "*.css" | "*.png"

  Common.nodeInstall(jqDir)
  // Minifies the plugins in jquery/vendor into jquery/target/vendor.
  Common.nodeScript("build", jqDir)

  val vendorFiles = jqueryVendorDirs.flatMap(dir => ((modules / dir) ** assets).get) ++
    jqueryVendorTopLevelDirs.flatMap(dir => ((modules / dir) * assets).get)

  // Plugins with no maintained npm release are kept as source in jquery/vendor, with their
  // images, fonts and licence notices; copy them and their minified twins as-is.
  val pluginDirs =
    Seq(
      jqDir / "vendor",
      jqDir / "target" / "vendor"
    )

  val pluginFiles =
    pluginDirs.flatMap { dir =>
      (dir ** "*").get
        .filter(_.isFile)
        .pair(rebase(dir, webOut / "vendor"))
    }

  val filesToCopy =
    vendorFiles.pair(rebase(modules, webOut / "vendor")) ++ pluginFiles

  // List the datepicker language packs for JQueryDatepicker.
  // It is returned with the copied files so it is packaged alongside them.
  val i18nDir         = modules / "jquery-ui/ui/i18n"
  val datepickerLangs = webOut / "vendor/jquery-ui/ui/i18n/datepicker-langs.txt"
  val localeCodes = (i18nDir * "datepicker-*.js").get.map(_.base.stripPrefix("datepicker-")).sorted
  require(localeCodes.nonEmpty, s"No datepicker language packs found in $i18nDir")
  IO.writeLines(datepickerLangs, localeCodes)

  IO.copy(filesToCopy).toSeq :+ datepickerLangs
}.taskValue

clean := {
  clean.value
  val baseSwagger  = baseDirectory.value / "swaggerui"
  val baseGraphiQL = baseDirectory.value / "graphiql"
  val jqueryDir    = baseDirectory.value / "jquery"

  Common.nodeScript("clean", baseSwagger)
  Common.nodeScript("clean", baseGraphiQL)
  Common.nodeScript("clean", jqueryDir)
  (adminConsoleJar / clean).value
}
