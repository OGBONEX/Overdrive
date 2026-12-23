(() => {
  const DEFAULT_SKIN = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAEAAAABACAMAAACdt4HsAAAAdVBMVEUAAAD///+3g2sAzMyzeV4KvLyqclkAr68ApKSbY0mUYD4ElZWPXj6QWT8FiIiBUzkAf38Denp2SzNVVVV3QjVSPYlqQDBKSkpGOqUAaGhBNZs/Pz86MYk3Nzc/KhVJJRAoKCg0JRIzJBFCHQorHg0mGgokGAjoejraAAAAAXRSTlMAQObYZgAAAtFJREFUeNrtlm132jAMhelKFWuOHdr1hYYkZcbz//+Ju5LjsXRwEujHcSNsOefc50gmEK+KYgyIEJtRq0sVw4AQwBN0DQBmudyTyl0OgDvgcz0g5iZcbuFyQAggxGFoXAO5+nKA7AFUN/m6GAB3BCM29QfU1MuN4kwyDhAIWASZgmZxye7HlEJAwC9XEhxikPvDot6jDLz+tib+qeshBC0D1FmAVpxiZFqviYjVldvQRuYB+vhxorsX4pc7Suz0VkgKCku+/5AYInp9JWIoaf0pCSTOAlJMjuvmu6s/np8PSJqaHW4KIC4BNA5+FuPh44Dv32HBTh7HX9DCX2UH9f1+X9b3xMDSfTeq3K+qyjARnQTs933/B8AO4pMAAvxsBbOABwDmKzjfgpEWPlfQtl273W47TG2L2UKVIWYyVc4NRlgrZJg2kCyOgO4I2ELWe1tVlgij5pDa1Q/A+/sG6REwGtsC8I+P3sAiA3IlWAm1G6sALE4DEI9QMUluxIXPZtQ7JPMEIG0IoYPE5I0C/AiwAmFmJ5cKi2kFCLgVJGV7YxQwtqAFERETY4CboCkAKrOHrJSNbSi5LJkyQgGII6CdAiw8Xso2xkquACMAlTYyqaBTo2CQQdZbhNEiNEMCv2diBUBTwNtbN+pNBZcyYLQiccPvCYBCmAD6HVw/xLqTdJe/DNTjYZMEHSHZZgBnAP8N6PudGHc9hBEA7Wnbep/3BSyMTPDmLVDE6qb/Ug9ZlYEqJKubbvqk2ZetvJOIiCW/5sChAMdEX6jgoSLoKxUYx4taKOeFti0v3Q1UXu2ieUBxdgBB+jpXgo7LAJ0A2iPAZjNiaQUFgKycB4rG/4OiI/DcecGJWC6Vm68AZkgrkJxhzUeDrMtagASgdqUwLd9ESABOASqdFjxE5UlABmnvap8BnDsvFL/YZwCnzwsK4ALgGcCJ8wLnTUCQTP/8Hn4DsAh5tPm8HxQAAAAASUVORK5CYII=";
  const SOURCES = [
    "https://cdn.jsdelivr.net/npm/skinview3d@3.4.2/bundles/skinview3d.bundle.min.js",
    "https://unpkg.com/skinview3d@3.4.2/bundles/skinview3d.bundle.min.js"
  ];

  function loadImage(src) {
    return new Promise((resolve, reject) => {
      const image = new Image();
      image.onload = () => resolve(image);
      image.onerror = () => reject(new Error("The default player texture could not be loaded."));
      image.src = src;
    });
  }

  function loadScript(src) {
    return new Promise((resolve, reject) => {
      const script = document.createElement("script");
      script.src = src;
      script.async = true;
      script.crossOrigin = "anonymous";
      script.onload = () => window.skinview3d?.SkinViewer
        ? resolve()
        : reject(new Error("The 3D renderer did not initialize."));
      script.onerror = () => reject(new Error("Could not load the 3D renderer."));
      document.head.appendChild(script);
    });
  }

  async function loadLibrary() {
    let lastError;
    for (const src of SOURCES) {
      try { await loadScript(src); return; }
      catch (error) { lastError = error; }
    }
    throw lastError || new Error("The 3D renderer is unavailable.");
  }

  class OverdriveSkinViewer {
    constructor(canvas) {
      this.canvas = canvas;
      this.skinSource = null;
      this.capeSource = null;
      this.model = "auto";
      this.mode = "idle";
      this.zoom = 1;
      this.camera = "front";
      this.instance = null;
      this.defaultImage = null;

      this.ready = Promise.all([loadLibrary(), loadImage(DEFAULT_SKIN)]).then(([, image]) => {
        this.defaultImage = image;
        this.resizeTarget = canvas.closest(".mc-stage") || canvas.parentElement || canvas;
        const rect = this.resizeTarget.getBoundingClientRect();
        this.instance = new window.skinview3d.SkinViewer({
          canvas,
          width: Math.max(1, Math.round(rect.width || 640)),
          height: Math.max(1, Math.round(rect.height || 640)),
          skin: image,
          model: "default",
          fov: 42,
          zoom: 0.68,
          background: null
        });
        this.instance.controls.enablePan = false;
        this.instance.controls.enableRotate = true;
        this.instance.controls.enableZoom = true;
        this.instance.controls.enableDamping = true;
        this.instance.controls.dampingFactor = 0.08;
        this.instance.pixelRatio = Math.min(window.devicePixelRatio || 1, 2);
        this.instance.globalLight.intensity = 2.4;
        this.instance.cameraLight.intensity = 0.65;
        this.instance.animation = new window.skinview3d.IdleAnimation();
        this.resizeObserver = "ResizeObserver" in window
          ? new ResizeObserver(() => this.resize())
          : null;
        this.resizeObserver?.observe(this.resizeTarget);
        window.addEventListener("resize", this.onResize);
        document.addEventListener("visibilitychange", this.onVisibility);
        this.instance.renderPaused = document.hidden;
        canvas.closest(".mc-stage")?.classList.add("is-ready");
        return this;
      });
      this.onResize = () => this.resize();
      this.onVisibility = () => {
        if (this.instance) this.instance.renderPaused = document.hidden;
      };
    }

    resize() {
      if (!this.instance) return;
      const rect = this.resizeTarget.getBoundingClientRect();
      const width = Math.max(1, Math.round(rect.width || 640));
      const height = Math.max(1, Math.round(rect.height || 640));
      if (this.instance.width !== width) this.instance.width = width;
      if (this.instance.height !== height) this.instance.height = height;
    }

    async setSkin(image) {
      await this.ready;
      this.skinSource = image || this.defaultImage;
      this.applySkin();
    }

    applySkin() {
      if (!this.instance || !this.skinSource) return;
      const model = this.model === "auto" ? "auto-detect" : this.model === "slim" ? "slim" : "default";
      this.instance.loadSkin(this.skinSource, { model });
    }

    async setCape(image) {
      await this.ready;
      this.capeSource = image || null;
      this.instance.loadCape(this.capeSource);
    }

    async setModel(model) {
      await this.ready;
      this.model = model;
      this.applySkin();
    }

    async setAnimation(mode) {
      await this.ready;
      this.mode = mode;
      const library = window.skinview3d;
      const animations = {
        idle: () => new library.IdleAnimation(),
        walk: () => new library.WalkingAnimation(),
        run: () => new library.RunningAnimation(),
        crouch: () => new library.CrouchAnimation(),
        hit: () => new library.HitAnimation()
      };
      this.instance.animation = (animations[mode] || animations.idle)();
    }

    async setCamera(view) {
      await this.ready;
      this.camera = view;
      // OrbitControls captured its initial camera position before skinview3d
      // applied the configured zoom. controls.reset() restores that stale pose
      // and can place the camera too close to the player. Rebuild the pose from
      // the current FOV and zoom instead.
      this.instance.controls.target.set(0, 0, 0);
      this.instance.resetCameraPose();
      this.instance.controls.update();
      const angles = { back: Math.PI, side: Math.PI / 2, front: 0 };
      this.instance.playerWrapper.rotation.y = angles[view] ?? angles.front;
    }

    async setZoom(value) {
      await this.ready;
      this.zoom = Math.max(0.6, Math.min(1.5, Number(value) || 1));
      // 1.0 on the UI slider maps to a calmer 0.68 library zoom. skinview3d
      // fills almost the entire canvas at zoom 1.0, so this leaves room around
      // the head, feet and cape in every preset view.
      this.instance.zoom = this.zoom * 0.68;
    }

    async reset() {
      await this.ready;
      this.instance.controls.target.set(0, 0, 0);
      this.instance.resetCameraPose();
      this.instance.controls.update();
      this.instance.playerWrapper.rotation.set(0, 0, 0);
      await this.setZoom(1);
      await this.setAnimation("idle");
      this.camera = "front";
    }

    defaultSkinData() {
      return DEFAULT_SKIN;
    }
  }

  window.OverdriveSkinViewer = OverdriveSkinViewer;
})();