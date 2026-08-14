import Path.{flat, rebase}
import _root_.io.circe.parser._

libraryDependencies += "org.mockito" % "mockito-core" % "5.23.0" % Test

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

lazy val jql = Seq(
  "jquery.fancybox.js",
  "jquery.scrollTo.js",
  "jquery.stars.js",
  "jquery.stylish-select.js",
  "jquery.hint.js",
  "jquery.timer.js"
)
lazy val jqlc = Seq("fancybox/jquery.fancybox.css", "jquery.stylish-select.css")
lazy val jqc  = Seq("jquery-migrate.js", "jquery.js")

yuiResources := {
  val bd      = (Compile / resourceDirectory).value / "web"
  val jqlDir  = bd / "jquerylib"
  val jqcDir  = bd / "jquerycore"
  val jqlcDir = bd / "css/jquerylib"
  jql.map(jqlDir./) ++
    jqc.map(jqcDir./) ++
    jqlc.map(jqlcDir./)
}

yuiResources ++= Seq("js/bootstrap.js", "css/bootstrap.css").map(p =>
  (Compile / resourceDirectory).value / "web/bootstrap" / p
)

enablePlugins(YUICompressPlugin)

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

// Pull in the jQuery libraries. Upstream layouts don't match the flat filenames
// the Sections wrappers hard-code, so jquery/ assembles them from npm.
Compile / resourceGenerators += Def.task {
  val jqDir  = baseDirectory.value / "jquery"
  val webSrc = jqDir / "target/assembled/web"
  val webOut = (Compile / resourceManaged).value / "web"

  Common.nodeInstall(jqDir)
  Common.nodeScript("build", jqDir)

  IO.copy(
    (webSrc ** "*").pair(rebase(webSrc, webOut))
  ).toSeq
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
