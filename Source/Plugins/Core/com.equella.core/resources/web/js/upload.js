//
//Sets it all up.  Use ProgressRenderer.SHOW_PROGRESS_FUNCTION 
//
// @param progressUrl A URL for the progress servlet.  Must include the id parameter e.g. .../progress?id=blah
// @param $bar A jquery selector for the DIV to use
// @param callback Method to call when this upload finishes.  Takes one parameter: uploadsInProgress (boolean)
//			e.g. if uploadsInProgress = true you probably won't want to refresh the page.
//
function showProgress(progressUrl, $bar, callback)
{
	var $progElem = null;
	if (typeof ($bar) == 'undefined')
	{
		//this comes from the file upload component when renderBar=true
		$progElem = $('.progressbar');
	}
	else
	{
		$progElem = $bar;
	}
	setupProgression(progressUrl, $progElem, null, callback);
}

var allUploads = [];

function _registerUpload($progElem)
{
	//don't duplicate registered uploads...
	var uploads = _getUploads();
	for (var i = 0; i < uploads.length; i++)
	{
		var upload = uploads[i];
		if (upload.id == $progElem.attr('id'))
		{
			return;
		}
	}
	uploads.push({
		id : $progElem.attr('id')
	});
}

function unregisterUpload($progElem)
{
	var uploads = _getUploads();
	for (var i = 0; i < uploads.length; i++)
	{
		var upload = uploads[i];
		if (upload.id == $progElem.attr('id'))
		{
			uploads.splice(i, 1);
			return;
		}
	}
}

function _getUploads()
{
	return allUploads;
}

function _uploadsInProgress($progElem)
{
	return _getUploads().length !== 0;
}

function updateProgression(progressUrl, $progElem, timer, callback)
{
	function stopProgress()
	{
		timer.stop();
		$progElem.data('progressTimer', null);
	}
	
	function onError(data)
	{
		stopProgress();
		unregisterUpload($progElem);
		if (data.errorMessage != 'PROGRESSID_NOT_FOUND')
		{
			alert("Error uploading file: " + data.errorMessage);
		}
	}
	
	function jsonCallback(data, textStatus)
	{
		if (textStatus != "success" || data.errorMessage)
		{
			onError(data);
		}
		else
		{
			var percent = data.percent; 
			if (percent == -1)
			{
				//good enough for now
				percent = 50;
			}
			
			var progress = {
				Current : data.percent,
				AnimateTimeOut : 600
			};
			$progElem.progression(progress);
			
			if (data.finished)
			{
				stopProgress();
				unregisterUpload($progElem);
				
				var inProgress = _uploadsInProgress($progElem);
				
				if (data.forwardUrl !== '')
				{
					if (!inProgress)
					{
						parent.window.location = data.forwardUrl;
					}
				}
				else if (typeof (callback) == 'function')
				{
					callback(inProgress);
				}
			}
		}
	}
	
	$.getJSON(progressUrl, jsonCallback);
}

function setupProgression(progressUrl, $progElem, $fileElem, callback)
{
	if ($fileElem)
	{
		if ($fileElem.val() === '')
		{
			return;
		}
	}
	_registerUpload($progElem);
	function timerFunc(timer)
	{
		updateProgression(progressUrl, $progElem, timer, callback);
	}

	$progElem.css('display', 'block');
	$progElem.data('progressTimer', $.timer(600, timerFunc, $progElem));
}
