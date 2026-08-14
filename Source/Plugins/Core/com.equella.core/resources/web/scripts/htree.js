function makeClickable($ul) {
  $ul
    .on("click", ".lineItem", function () {
      var $checkbox = $(this).find(".selection");
      $checkbox.prop("checked", !$checkbox.prop("checked"));
    })
    .on("click", ".selection", function (event) {
      event.stopPropagation();
    });
}
