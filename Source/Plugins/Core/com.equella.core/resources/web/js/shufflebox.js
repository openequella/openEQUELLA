function setupShuffleBox(left, right, buttons, changeHandler)
{
	$(buttons[0]).on("click", (event) => {
		moveAll(left, right);
		changeHandler();
		event.preventDefault();
	});

	$(buttons[1]).on("click", (event) => {
		moveSelected(left, right);
		changeHandler();
		event.preventDefault();
	});

	$(buttons[2]).on("click", (event) => {
		moveSelected(right, left);
		changeHandler();
		event.preventDefault();
	});

	$(buttons[3]).on("click", (event) => {
		moveAll(right, left);
		changeHandler();
		event.preventDefault();
	});

	$(left).on("change", () => {
		updateButtons(left, right, buttons);
	});

	$(right).on("change", () => {
		updateButtons(left, right, buttons);
	});

	updateButtons(left, right, buttons);
}

function updateButtons(left, right, buttons)
{
	if( !$(left).is(':disabled') && !$(right).is(':disabled') )
	{
		var lopts = left.options.length
		var lall = $(buttons[0]);
		var lone = $(buttons[1]);
		var lselopts = getSelectedTexts(left).length;

		var ropts = right.options.length;
		var rone = $(buttons[2]);
		var rall = $(buttons[3]);
		var rselopts = getSelectedTexts(right).length;



		if(lopts > 0)
		{
			enableDisableButton(lall, true);
			if(lselopts > 0)
			{
				enableDisableButton(lone, true);
			}
			else
			{
				enableDisableButton(lone, false);
			}
		}
		else
		{
			enableDisableButton(lall, false);
			enableDisableButton(lone, false)
		}

		if(ropts > 0)
		{
			enableDisableButton(rall, true);
			if(rselopts > 0)
			{
				enableDisableButton(rone, true);
			}
			else
			{
				enableDisableButton(rone, false);
			}
		}
		else
		{
			enableDisableButton(rall, false);
			enableDisableButton(rone, false)
		}
	}
}

function enableDisableButton(button, enable)
{
	if(enable)
	{
		button.prop("disabled", false);
	}
	else
	{
		button.prop("disabled", true);
	}
}

function disableShuffleBox(left, right, buttons, disable)
{
	if (disable)
	{
		$(left).prop('disabled', true);
		$(right).prop('disabled', true);
		$(buttons).prop('disabled', true);
	}
	else
	{
		$(left).prop('disabled', false);
		$(right).prop('disabled', false);
		updateButtons(left, right, buttons);
	}
}
