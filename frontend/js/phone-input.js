/**
 * International Phone Input Component
 * Features:
 * - Real Country Flag Images (via FlagCDN - works on all Windows browsers)
 * - Searchable Country Dropdown by country name or dial code
 * - Smart auto-formatting with hyphens (e.g. 936-668-1234)
 * - Backspace friendly masking
 * - Combines into international string (e.g. +1 936-668-1234 or +90 532-123-4567)
 * - Guarantees <= 20 characters for backend VARCHAR(20) database compatibility
 */

const PhoneInput = (() => {
  const COUNTRIES = [
    { name: "United States", code: "us", dial: "+1" },
    { name: "Turkey", code: "tr", dial: "+90" },
    { name: "Canada", code: "ca", dial: "+1" },
    { name: "United Kingdom", code: "gb", dial: "+44" },
    { name: "Germany", code: "de", dial: "+49" },
    { name: "Azerbaijan", code: "az", dial: "+994" },
    { name: "France", code: "fr", dial: "+33" },
    { name: "Netherlands", code: "nl", dial: "+31" },
    { name: "Italy", code: "it", dial: "+39" },
    { name: "Spain", code: "es", dial: "+34" },
    { name: "Australia", code: "au", dial: "+61" },
    { name: "Switzerland", code: "ch", dial: "+41" },
    { name: "Sweden", code: "se", dial: "+46" },
    { name: "Norway", code: "no", dial: "+47" },
    { name: "United Arab Emirates", code: "ae", dial: "+971" },
    { name: "Saudi Arabia", code: "sa", dial: "+966" },
    { name: "Qatar", code: "qa", dial: "+974" },
    { name: "Japan", code: "jp", dial: "+81" },
    { name: "South Korea", code: "kr", dial: "+82" },
    { name: "Brazil", code: "br", dial: "+55" },
    { name: "Mexico", code: "mx", dial: "+52" },
    { name: "India", code: "in", dial: "+91" },
    { name: "China", code: "cn", dial: "+86" }
  ];

  function getFlagImg(code, name = "") {
    return `<img src="https://flagcdn.com/20x15/${code.toLowerCase()}.png" width="20" height="15" alt="${name}" class="rounded-1 shadow-sm me-1" style="vertical-align: middle;">`;
  }

  /**
   * Auto-formats 7-digit local numbers as XXX-XXXX and 10-digit numbers as XXX-XXX-XXXX
   */
  function formatDigits(rawDigits) {
    const digits = String(rawDigits || "").replace(/\D/g, "").slice(0, 10);
    if (digits.length <= 3) return digits;
    if (digits.length <= 7) return `${digits.slice(0, 3)}-${digits.slice(3)}`;
    return `${digits.slice(0, 3)}-${digits.slice(3, 6)}-${digits.slice(6)}`;
  }

  /**
   * Renders the complete phone input HTML markup
   */
  function renderMarkup(instanceId, isRequired = false, placeholder = "936-668-1234") {
    const defaultCountry = COUNTRIES[0]; // US
    return `
      <div class="input-group international-phone-group" id="phone_group_${instanceId}">
        <button class="btn btn-outline-secondary dropdown-toggle d-flex align-items-center gap-1 phone-country-btn"
                type="button"
                data-bs-toggle="dropdown"
                aria-expanded="false"
                id="phone_btn_${instanceId}">
          <span class="country-flag">${getFlagImg(defaultCountry.code, defaultCountry.name)}</span>
          <span class="country-dial small fw-bold">${defaultCountry.dial}</span>
        </button>

        <div class="dropdown-menu shadow-lg p-2 phone-country-dropdown" style="min-width: 270px; max-height: 290px; overflow-y: auto;">
          <div class="p-1 mb-2 border-bottom sticky-top bg-white">
            <input type="text"
                   class="form-control form-control-sm phone-search-input"
                   placeholder="Search country or code..."
                   id="phone_search_${instanceId}"
                   autocomplete="off">
          </div>
          <div class="phone-country-list" id="phone_list_${instanceId}">
            <!-- Populated via script -->
          </div>
        </div>

        <input type="tel"
               class="form-control phone-number-input"
               id="phone_input_${instanceId}"
               placeholder="${placeholder}"
               autocomplete="tel"
               ${isRequired ? 'required' : ''}>
      </div>
    `;
  }

  /**
   * Initializes event listeners on an instance
   */
  function attach(instanceId, initialValue = "") {
    const group = document.getElementById(`phone_group_${instanceId}`);
    if (!group) return null;

    const btn = document.getElementById(`phone_btn_${instanceId}`);
    const flagSpan = btn ? btn.querySelector(".country-flag") : null;
    const dialSpan = btn ? btn.querySelector(".country-dial") : null;
    const searchInput = document.getElementById(`phone_search_${instanceId}`);
    const listContainer = document.getElementById(`phone_list_${instanceId}`);
    const numInput = document.getElementById(`phone_input_${instanceId}`);

    if (!btn || !numInput || !listContainer) return null;

    let selectedCountry = COUNTRIES[0]; // Default US +1

    // Parse initial value if provided (e.g. "+90 532-123-4567" or "555-0142")
    if (initialValue) {
      const match = COUNTRIES.find(c => initialValue.startsWith(c.dial));
      if (match) {
        selectedCountry = match;
        const rest = initialValue.replace(match.dial, "").trim();
        numInput.value = formatDigits(rest);
      } else {
        numInput.value = formatDigits(initialValue);
      }
    }
    updateButtonDisplay();

    // Populate country list items
    function populateList(query = "") {
      const q = String(query || "").trim().toLowerCase();
      const filtered = COUNTRIES.filter(c =>
        c.name.toLowerCase().includes(q) ||
        c.dial.includes(q) ||
        c.code.toLowerCase().includes(q)
      );

      if (filtered.length === 0) {
        listContainer.innerHTML = `<div class="p-2 text-muted small text-center">No countries found</div>`;
        return;
      }

      listContainer.innerHTML = filtered.map(c => `
        <button type="button"
                class="dropdown-item py-2 px-2 d-flex justify-content-between align-items-center rounded ${c.code === selectedCountry.code ? 'active bg-light text-dark' : ''}"
                data-code="${c.code}">
          <div class="d-flex align-items-center gap-2">
            ${getFlagImg(c.code, c.name)}
            <span class="small fw-semibold text-truncate" style="max-width: 150px;">${c.name}</span>
          </div>
          <span class="badge bg-secondary small">${c.dial}</span>
        </button>
      `).join("");
    }

    populateList();

    // Filter list on search
    if (searchInput) {
      searchInput.addEventListener("input", () => {
        populateList(searchInput.value);
      });
    }

    // Prevent dropdown from closing when clicking inside search input
    const dropdownMenu = group.querySelector(".phone-country-dropdown");
    if (dropdownMenu) {
      dropdownMenu.addEventListener("click", (e) => {
        if (!e.target.closest(".dropdown-item")) {
          e.stopPropagation();
        }
      });
    }

    // Country selection
    listContainer.addEventListener("click", (e) => {
      const item = e.target.closest(".dropdown-item");
      if (!item) return;
      const code = item.dataset.code;
      const match = COUNTRIES.find(c => c.code === code);
      if (match) {
        selectedCountry = match;
        updateButtonDisplay();
        // Close dropdown
        if (window.bootstrap && bootstrap.Dropdown) {
          const bsDropdown = bootstrap.Dropdown.getInstance(btn) || new bootstrap.Dropdown(btn);
          if (bsDropdown) bsDropdown.hide();
        }
        numInput.focus();
      }
    });

    function updateButtonDisplay() {
      if (flagSpan) flagSpan.innerHTML = getFlagImg(selectedCountry.code, selectedCountry.name);
      if (dialSpan) dialSpan.textContent = selectedCountry.dial;
    }

    // Auto-masking / Hyphenation
    numInput.addEventListener("input", (e) => {
      const cursor = numInput.selectionStart;
      const prevLength = numInput.value.length;
      const formatted = formatDigits(numInput.value);
      numInput.value = formatted;

      if (e.inputType === "deleteContentBackward" && prevLength > formatted.length) {
        numInput.setSelectionRange(cursor, cursor);
      }
    });

    return {
      getFullNumber() {
        const rawDigits = numInput.value.replace(/\D/g, "");
        if (!rawDigits) return "";
        return `${selectedCountry.dial} ${formatDigits(rawDigits)}`;
      },
      setValue(val) {
        if (!val) {
          numInput.value = "";
          return;
        }
        const match = COUNTRIES.find(c => val.startsWith(c.dial));
        if (match) {
          selectedCountry = match;
          updateButtonDisplay();
          numInput.value = formatDigits(val.replace(match.dial, "").trim());
        } else {
          numInput.value = formatDigits(val);
        }
      },
      setFullNumber(val) {
        this.setValue(val);
      }
    };
  }

  return {
    COUNTRIES,
    getFlagImg,
    formatDigits,
    renderMarkup,
    attach
  };
})();

window.PhoneInput = PhoneInput;
