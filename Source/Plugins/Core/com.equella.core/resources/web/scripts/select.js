var selectedGroupingID = "grouping0";

function setupClick(id, $hidden, newGrouping)
{
	$('#' + id).click(function(){
		$('li.select').removeClass('selected');
		$(this).addClass('selected');
		var id = $(this).attr('id');
		$hidden.val(id);
		selectedGroupingID = id;
	});

  $(document).ready(function () {
    selectedGroupingID = $hidden.val();

    $("li.select").removeClass("selected");
    $("#" + selectedGroupingID).addClass("selected");
  });

	if(newGrouping)
	{
		$('li.select').removeClass('selected');
		$hidden.val(id);
    selectedGroupingID = id
		$('#' + id).addClass('selected');
	}

	$('#myTab a').click(function (e) {
		e.preventDefault();
		$(this).tab('show');
	});
}

function selectResult($link, select, resultId)
{
	var position = $('#'+selectedGroupingID).siblings().last();
	if(position.length > 0)
	{
		$link.parents('li').transfer({to: $('#'+selectedGroupingID).siblings().last(), duration: 500});
	}
	else
	{
		$link.parents('li').transfer({to: $('#'+selectedGroupingID), duration: 500});
	}
	select(resultId);
}

function selectResults(select)
{
	$('#search-result-list').transfer({to: $('#'+selectedGroupingID), duration: 500})  ;
	select();
}


function selectOther(select)
{
	var position = $('#'+selectedGroupingID).siblings().last();
	if(position.length > 0)
	{
		$('input[type="radio"]:checked:visible').not(":disabled").transfer({to: $('#'+selectedGroupingID).siblings().last(),duration:500});
	}
	else
	{
		$('input[type="radio"]:checked:visible').not(":disabled").transfer({to: $('#'+selectedGroupingID), duration: 500});
	}
	select();
}
