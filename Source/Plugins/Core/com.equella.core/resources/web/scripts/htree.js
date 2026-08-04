function makeClickable($ul) {
  $ul
    .on("click", ".lineItem", function () {
      var $checkbox = $(this).find(".selection");
      $checkbox.attr("checked", !$checkbox.attr("checked"));
    })
    .on("click", ".selection", function (event) {
      event.stopPropagation();
    });
}
