var AutoSubmit =
{
  setupAutoSubmit(field, button) {
    const $field = $(field);
    const $button = $(button);

    $field.on({
      "keydown keypress": (evt) => {
        if (!AutoSubmit.isEnter(evt)) {
          return;
        }

        if (evt.type === "keydown") {
          $button.trigger("click");
        }

        return false;
      },
      focus: () => $button.addClass("autoselect"),
      blur: () => $button.removeClass("autoselect"),
    });
  },

	isEnter: function(evt)
	{
		var key = 0;
		if (evt && evt.keyCode)
		{
			key = evt.keyCode;
		}
		else if (evt && evt.which)
		{
			key = evt.which;
		}

		if (key == 13)
		{
			return true;
		}
		return false;
	}
};
