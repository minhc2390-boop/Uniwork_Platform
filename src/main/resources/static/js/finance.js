document.addEventListener("DOMContentLoaded", function () {
  var filterBtns = document.querySelectorAll(".filter-btn");
  var tableRows = document.querySelectorAll(".transaction-row");
  var searchInput = document.getElementById("transactionSearch");

  function filterTransactions() {
    var activeFilter = document.querySelector(".filter-btn.active");
    var filterValue = activeFilter ? activeFilter.getAttribute("data-filter") : "ALL";
    var searchText = searchInput ? searchInput.value.trim().toLowerCase() : "";

    tableRows.forEach(function (row) {
      var status = row.getAttribute("data-status");
      var text = row.textContent.toLowerCase();
      var matchFilter = filterValue === "ALL" || status === filterValue;
      var matchSearch = searchText === "" || text.indexOf(searchText) !== -1;
      row.style.display = (matchFilter && matchSearch) ? "" : "none";
    });
  }

  filterBtns.forEach(function (btn) {
    btn.addEventListener("click", function () {
      filterBtns.forEach(function (b) {
        b.classList.remove("active");
      });
      btn.classList.add("active");
      filterTransactions();
    });
  });

  if (searchInput) {
    searchInput.addEventListener("input", filterTransactions);
  }
});
