function drmLicenseResponse(type, id, closeDialog)
{
	closeDialog(function()
	{
		var removeLicenseLinks = function()
		{
			var licenseLinks = $('.drmlink_license');
			licenseLinks.toggleClass("drmlink_preview");
			licenseLinks.each(function()
			{
				this.onclick = null;
			});
			licenseLinks.off("click").on("click", function(event) {
				// Remove "drmLink" from id and click that
				var viewerLinkId = this.id.substring(0, this.id.length - 7);
				$('#' + viewerLinkId).trigger("click");
				event.preventDefault();
			});
			$('.drmlink_viewer').toggleClass("drmlink_viewer");
		};
		if (type == 'preview')
		{
			var $prv = $('#' + id + 'previewLink');
			$prv.trigger("click");
			removeLicenseLinks();
		}
		else
			if (type == 'accept')
			{
				removeLicenseLinks();
				$('#' + id).trigger("click");
			}
	});
}

function hideReject(id)
{
	if (history.length <= 1)
	{
		$('#' + id).hide();
	}
}
