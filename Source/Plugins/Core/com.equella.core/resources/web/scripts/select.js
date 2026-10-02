// The grouping new entries are added to. Starts as the root grouping, whose id is
// ExpressionSelectorSection.DEFAULT_GROUPING: the server renders groupings as
// "grouping" + a per-request counter, and numbers the root first.
let selectedGroupingID = "grouping0";

// Register once when this script loads.
$(document).on("click", "#myTab a", function (event) {
  event.preventDefault();
  $(this).tab("show");
});

const setupClick = (id, $hidden, newGrouping) => {
  const selectGrouping = (groupingId) => {
    $("li.select").removeClass("selected");
    $("#" + groupingId).addClass("selected");
    $hidden.val(groupingId);
    selectedGroupingID = groupingId;
  };

  $("#" + id).on("click", () => selectGrouping(id));

  selectGrouping(newGrouping ? id : $hidden.val());
}

const selectResult = ($link, select, resultId) => {
  applyTransferEffect($link.parents("li"));
  select(resultId);
}

const selectResults = (select)=> {
  applyTransferEffect(
    $("#search-result-list"),
    $("#" + selectedGroupingID),
  );
  select();
}


const selectOther = (select) => {
  applyTransferEffect(
    $('input[type="radio"]:checked:visible').not(":disabled"),
  );
  select();
}

const applyTransferEffect = (
  $source,
  $target = $("#" + selectedGroupingID).siblings().last(),
) => {
  const $destination =
    $target.length ? $target : $("#" + selectedGroupingID);

  if (!$source.length || !$destination.length) {
    return;
  }
  $source.transfer({ to: $destination, duration: 500 });

};
