(() => {
  const $ = selector => document.querySelector(selector);
  const key = "overdrive-local-minecraft-v1";
  const form = $("#mc-form");
  const nameInput = $("#mc-name");
  const skinInput = $("#mc-skin");
  const capeInput = $("#mc-cape");
  const saveStatus = $("#mc-save-status");
  const status = $("#mc-status");
  const stage = $(".mc-stage");
  const loading = $("#mc-preview-loading");
  const canvas = $("#mc-preview");
  const modelSelect = $("#mc-model");
  const animationSelect = $("#mc-animation");
  const viewSelect = $("#mc-view");
  const zoomInput = $("#mc-zoom");
  const zoomLabel = $("#mc-zoom-level");

  let profile = { name: "", skin: "", cape: "", model: "wide", wearCape: true };
  let draft = { skin: null, cape: null };
  let viewer = null;
  let loadSequence = 0;
  let skinUploadSequence = 0;
  let capeUploadSequence = 0;
  let skinUploadTask = Promise.resolve();
  let capeUploadTask = Promise.resolve();
  let lookupSequence = 0;

  function validName(name) {
    return /^[A-Za-z0-9_]{3,16}$/.test(name);
  }

  function readImage(source) {
    return new Promise((resolve, reject) => {
      const image = new Image();
      image.onload = () => resolve(image);
      image.onerror = () => reject(new Error("This PNG could not be decoded."));
      image.src = source;
    });
  }

  function readFile(file) {
    return new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = () => resolve(String(reader.result || ""));
      reader.onerror = () => reject(new Error("Could not read that file."));
      reader.readAsDataURL(file);
    });
  }

  async function validatePng(file, width, height) {
    if (!file) return null;
    if (file.type !== "image/png" || file.size > 1048576) {
      throw new Error("Choose a PNG file smaller than 1 MB.");
    }
    const data = await readFile(file);
    const image = await readImage(data);
    if (image.naturalWidth !== width || image.naturalHeight !== height) {
      throw new Error("This file must be exactly " + width + " × " + height + " pixels.");
    }
    return data;
  }

  function currentSkin() {
    return draft.skin !== null ? draft.skin : (profile.skin || "");
  }

  function currentCape() {
    return draft.cape !== null ? draft.cape : (profile.cape || "");
  }

  async function ensureViewer() {
    if (!viewer) {
      viewer = new window.OverdriveSkinViewer(canvas);
    }
    await viewer.ready;
    return viewer;
  }

  async function renderPreview() {
    const sequence = ++loadSequence;
    loading.textContent = "Preparing your player…";
    loading.hidden = false;
    try {
      const v = await ensureViewer();
      const [skinResult, capeResult] = await Promise.allSettled([
        currentSkin() ? readImage(currentSkin()) : Promise.resolve(null),
        currentCape() ? readImage(currentCape()) : Promise.resolve(null)
      ]);
      if (sequence !== loadSequence) return;

      const warnings = [];
      const skinImage = skinResult.status === "fulfilled" ? skinResult.value : null;
      const capeImage = capeResult.status === "fulfilled" ? capeResult.value : null;
      if (skinResult.status === "rejected") warnings.push("The saved skin could not be read, so Steve is shown.");
      if (capeResult.status === "rejected") warnings.push("The saved cape could not be read and has been hidden.");

      await v.setSkin(skinImage);
      await v.setCape(capeImage);
      await v.setModel(modelSelect.value);
      await v.setAnimation(animationSelect.value);
      await v.setCamera(viewSelect.value);
      await v.setZoom(Number(zoomInput.value) / 100);
      stage.classList.add("is-ready");
      loading.hidden = true;
      status.textContent = warnings.join(" ");
    } catch (error) {
      loading.hidden = false;
      loading.textContent = "3D preview unavailable";
      status.textContent = error.message || "Could not start the 3D preview. Check your connection and refresh.";
    }
  }

  function applyProfile(data) {
    profile = {
      name: typeof data.name === "string" ? data.name : "",
      skin: typeof data.skin === "string" ? data.skin : "",
      cape: typeof data.cape === "string" ? data.cape : "",
      model: data.model === "slim" ? "slim" : "wide",
      wearCape: data.wearCape !== false
    };
    draft = { skin: null, cape: null };
    nameInput.value = profile.name;
    modelSelect.value = profile.model === "slim" ? "slim" : "auto";
    skinInput.value = "";
    capeInput.value = "";
    renderPreview();
  }

  function loadLocalProfile() {
    try {
      const saved = JSON.parse(localStorage.getItem(key) || "null");
      if (saved && typeof saved === "object") {
        applyProfile(saved);
        status.textContent = "Your local profile is loaded.";
      }
    } catch {
      status.textContent = "Your browser could not read the saved profile.";
    }
  }

  skinInput.addEventListener("change", () => {
    const sequence = ++skinUploadSequence;
    const file = skinInput.files && skinInput.files[0];
    if (!file) return;
    skinUploadTask = (async () => {
      try {
        const data = await validatePng(file, 64, 64);
        if (sequence !== skinUploadSequence) return;
        draft.skin = data;
        status.textContent = "Skin preview updated. Save to keep the change.";
        await renderPreview();
      } catch (error) {
        if (sequence !== skinUploadSequence) return;
        skinInput.value = "";
        status.textContent = error.message;
      }
    })();
  });

  capeInput.addEventListener("change", () => {
    const sequence = ++capeUploadSequence;
    const file = capeInput.files && capeInput.files[0];
    if (!file) return;
    capeUploadTask = (async () => {
      try {
        const data = await validatePng(file, 64, 32);
        if (sequence !== capeUploadSequence) return;
        draft.cape = data;
        status.textContent = "Cape preview updated. Save to keep the change.";
        await renderPreview();
      } catch (error) {
        if (sequence !== capeUploadSequence) return;
        capeInput.value = "";
        status.textContent = error.message;
      }
    })();
  });

  $("#mc-remove-skin").addEventListener("click", () => {
    ++skinUploadSequence;
    skinInput.value = "";
    draft.skin = "";
    status.textContent = "The default Steve skin will be used. Save to keep the change.";
    renderPreview();
  });

  $("#mc-remove-cape").addEventListener("click", () => {
    ++capeUploadSequence;
    capeInput.value = "";
    draft.cape = "";
    status.textContent = "Cape removed from the preview. Save to keep the change.";
    renderPreview();
  });

  $("#mc-lookup").addEventListener("click", async () => {
    const name = nameInput.value.trim();
    if (!validName(name)) {
      status.textContent = "Enter a valid Minecraft username first.";
      nameInput.focus();
      return;
    }

    const sequence = ++lookupSequence;
    const local = (() => {
      try { return JSON.parse(localStorage.getItem(key) || "null"); }
      catch { return null; }
    })();

    if (local && typeof local.name === "string" && local.name.toLowerCase() === name.toLowerCase()) {
      applyProfile(local);
      status.textContent = "Your saved profile is loaded from this browser.";
      return;
    }

    const button = $("#mc-lookup");
    button.disabled = true;
    button.textContent = "Loading…";
    status.textContent = "Looking for a shared profile…";
    try {
      const response = await fetch("/api/profiles?name=" + encodeURIComponent(name), { cache: "no-store" });
      const contentType = response.headers.get("content-type") || "";
      if (!contentType.includes("application/json")) throw new Error("Shared profile storage is not available on this deployment.");
      const data = await response.json();
      if (sequence !== lookupSequence) return;
      if (!response.ok) throw new Error(data.error || "Profile not found.");
      applyProfile(data);
      status.textContent = "Shared profile loaded.";
    } catch (error) {
      if (sequence === lookupSequence) status.textContent = error.message || "Could not load that profile.";
    } finally {
      button.disabled = false;
      button.textContent = "Load";
    }
  });

  form.addEventListener("submit", async event => {
    event.preventDefault();
    const name = nameInput.value.trim();
    if (!validName(name)) {
      saveStatus.textContent = "Enter a valid Minecraft username before saving.";
      nameInput.focus();
      return;
    }

    const button = $("#mc-save");
    if (button.disabled) return;
    button.disabled = true;
    button.textContent = "Saving…";
    saveStatus.textContent = "Saving your profile…";

    try {
      await Promise.all([skinUploadTask, capeUploadTask]);
      const next = {
        name,
        skin: currentSkin(),
        cape: currentCape(),
        model: modelSelect.value === "slim" ? "slim" : "wide",
        wearCape: true
      };
      localStorage.setItem(key, JSON.stringify(next));
      profile = next;
      draft = { skin: null, cape: null };
      skinInput.value = "";
      capeInput.value = "";
      saveStatus.textContent = "Saved in this browser.";

      try {
        const response = await fetch("/api/profiles", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify(next)
        });
        const contentType = response.headers.get("content-type") || "";
        if (!contentType.includes("application/json")) throw new Error("Shared storage is unavailable.");
        const result = await response.json();
        if (!response.ok) throw new Error(result.error || "Shared save failed.");
        saveStatus.textContent = "Saved locally and shared by name.";
      } catch (error) {
        saveStatus.textContent = "Saved on this browser only. " + (error.message || "Shared storage is unavailable.");
      }
      renderPreview();
    } catch (error) {
      saveStatus.textContent = "Could not save in this browser. Check available storage space.";
    } finally {
      button.disabled = false;
      button.textContent = "Save profile";
    }
  });

  $("#mc-download-skin").addEventListener("click", () => {
    const data = currentSkin() || (viewer ? viewer.defaultSkinData() : "");
    if (!data) {
      status.textContent = "The default skin is still loading. Try again in a moment.";
      return;
    }
    const link = document.createElement("a");
    link.href = data;
    link.download = (nameInput.value.trim() || "astrax") + "-skin.png";
    document.body.appendChild(link);
    link.click();
    link.remove();
  });

  modelSelect.addEventListener("change", () => viewer && viewer.setModel(modelSelect.value));
  animationSelect.addEventListener("change", () => viewer && viewer.setAnimation(animationSelect.value));
  viewSelect.addEventListener("change", () => viewer && viewer.setCamera(viewSelect.value));
  zoomInput.addEventListener("input", () => {
    zoomLabel.value = zoomInput.value + "%";
    zoomLabel.textContent = zoomInput.value + "%";
    if (viewer) viewer.setZoom(Number(zoomInput.value) / 100);
  });

  loadLocalProfile();
  renderPreview();
})();