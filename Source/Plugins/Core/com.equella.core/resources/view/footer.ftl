<#include "/com.tle.web.freemarker@/macro/sections.ftl"/>
<div id="footer" role="contentinfo">
	<div id="footer-wrap">
		<div id="footer-inner">
			<div id="footer-links">
				<@bundlekey "footer.thankyou"/> <#if m.displayVersion??><span title="${m.fullVersion}">${b.key('footer.version')} ${m.displayVersion}</span></#if>
				<br>

				<#if m.displayClusterInfo>
					<@bundlekey value="footer.clusterinfo" params=[m.clusterNode!''?html, m.clusterMembers?html] />
					<br>
				</#if>

				<@bundlekey "footer.link.home"/> | <@bundlekey "footer.link.accessibility"/>
			</div>

			<div id="footer-copyright">
				<@bundlekey value="footer.link.copyright" params=[m.copyrightYear] />
			</div>
		</div>
	</div>
</div>
