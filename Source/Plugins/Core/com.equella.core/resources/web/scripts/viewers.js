function openConfig(data, updateFunc, defaultData, showFunc, closeFunc, okButton, popFunc)
{
	okButton.off('click');
	okButton.on('click', () => {
			updateFunc();
			closeFunc();
		}
	);
	if (!data)
	{
		data = defaultData;
	}
	popFunc(data);
	showFunc();
}
