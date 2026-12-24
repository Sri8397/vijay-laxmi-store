<script>
  // A product's photo: see it, and replace it from the gallery or the camera.
  import { onDestroy } from "svelte";
  import Shot from "./Shot.svelte";
  import { shrink } from "../lib/photo.js";

  // `image` is the saved address; `photo` is a new picture, sent with the product when it is saved.
  let { image = $bindable(""), photo = $bindable(""), category } = $props();

  let gallery = $state();
  let camera = $state();
  let video = $state();
  let stream = $state(null);
  let error = $state("");
  let gone = false;

  async function use(source) {
    error = "";
    try {
      photo = await shrink(source);
    } catch (e) {
      // Our own messages say why; the browser's decoding errors do not help.
      error = e.message.startsWith("That ") ? e.message : "Could not read that photo. Try a JPG or PNG.";
    }
  }

  function picked(event) {
    const [file] = event.currentTarget.files;
    event.currentTarget.value = "";
    if (file) use(file);
  }

  // A phone has its own camera screen. A computer's webcam is shown right here.
  async function openCamera() {
    error = "";
    if (matchMedia("(pointer: coarse)").matches) return camera.click();
    try {
      const opened = await navigator.mediaDevices.getUserMedia({ video: { facingMode: "environment" } });
      stream = opened;
      if (gone) close();
    } catch {
      error = "The camera is not available. Allow it in your browser, or choose a photo.";
    }
  }

  function close() {
    stream?.getTracks().forEach((track) => track.stop());
    stream = null;
  }

  async function snap() {
    await use(video);
    close();
  }

  $effect(() => {
    if (video && stream) video.srcObject = stream;
  });
  onDestroy(() => {
    gone = true;
    close();
  });
</script>

<div class="picker">
  {#if stream}
    <!-- svelte-ignore a11y_media_has_caption -->
    <video bind:this={video} autoplay playsinline muted></video>
    <button type="button" class="btn btn-go" onclick={snap}>Capture</button>
    <button type="button" class="btn btn-line" onclick={close}>Stop camera</button>
  {:else}
    <Shot src={photo || image} {category} alt="Photo of this product" />
    <button type="button" class="btn btn-line" onclick={() => gallery.click()}>Choose from gallery</button>
    <button type="button" class="btn btn-line" onclick={openCamera}>Take photo</button>
    {#if photo || image}
      <button type="button" class="text-btn" onclick={() => (photo = image = "")}>Remove photo</button>
    {/if}
  {/if}
  <input bind:this={gallery} type="file" accept="image/*" hidden onchange={picked} />
  <input bind:this={camera} type="file" accept="image/*" capture="environment" hidden onchange={picked} />
  {#if error}<p class="form-error" role="alert">{error}</p>{/if}
  <details>
    <summary>Use a web link</summary>
    <label class="field"><span>Photo address</span><input bind:value={image} oninput={() => (photo = "")} maxlength="600" placeholder="https://…" /></label>
  </details>
</div>
