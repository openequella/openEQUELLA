<#include "/com.tle.web.freemarker@/macro/sections.ftl"/>
<#include "/com.tle.web.sections.standard@/textarea.ftl"/>
<#include "/com.tle.web.sections.standard@/filedrop.ftl"/>
<#include "/com.tle.web.sections.equella@/component/button.ftl"/>
<@css path="bulkcomments.css" />

<h3>${m.title}</h3>
<p><#if m.mandatoryMessage><span class="mandatory">* </span></#if>${m.subTitle}</p>

<#if m.mustHaveMessage><p class="mandatory">${b.key('error.musthavemessage')}</p></#if>

<@textarea section=s.commentField/>

<#if m.mandatoryMessage>
<script type="text/javascript">
	$(() => {
		const $okButton = $('#bss_bulkDialog_okButton').hide();
		setInterval(() => {
			const message = String($('#bwrto2_commentField').val() ?? "").trim();
			$okButton.toggle(message !== "");
		}, 2000);
	});
</script>
</#if>
