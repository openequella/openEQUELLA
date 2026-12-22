$(document).ready(function () {
    $(document).on("ajaxStart", () => { $("html").addClass("wait"); });
    $(document).on("ajaxStop", () => { $("html").removeClass("wait"); });
});
