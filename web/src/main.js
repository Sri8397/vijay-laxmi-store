import "@fontsource-variable/anek-latin/wdth.css";
import "@fontsource-variable/anek-devanagari/wdth.css";
import "./app.css";
import { mount } from "svelte";
import App from "./App.svelte";

mount(App, { target: document.getElementById("app") });

// Lets the shop be installed as an app.
if ("serviceWorker" in navigator) navigator.serviceWorker.register("/sw.js").catch(() => {});
