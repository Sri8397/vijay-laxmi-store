// A photo from the gallery or camera, made small enough to keep with the shop.
// Drawing it afresh also leaves behind where and when it was taken.
const LONGEST = 1000;

/** `source` is a chosen file or a playing video. Resolves to a JPEG data address. */
export async function shrink(source) {
  let picture = source;
  let url = "";
  try {
    if (source instanceof Blob) {
      picture = new Image();
      picture.src = url = URL.createObjectURL(source);
      await picture.decode();
    }
    const width = picture.naturalWidth || picture.videoWidth;
    const height = picture.naturalHeight || picture.videoHeight;
    if (!width || !height) throw new Error("No picture");
    const scale = Math.min(1, LONGEST / Math.max(width, height));
    const canvas = document.createElement("canvas");
    canvas.width = Math.round(width * scale);
    canvas.height = Math.round(height * scale);
    const c = canvas.getContext("2d");
    // A see-through picture would otherwise turn black as a JPEG.
    c.fillStyle = "#fff";
    c.fillRect(0, 0, canvas.width, canvas.height);
    c.drawImage(picture, 0, 0, canvas.width, canvas.height);
    return canvas.toDataURL("image/jpeg", 0.82);
  } finally {
    if (url) URL.revokeObjectURL(url);
  }
}
