import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { Provider } from "react-redux";
import "./index.css";
import './theme.css';
import App from "./App.jsx";
import store from "./app/store.js";
import ThemeProvider from './context/ThemeProvider';
createRoot(document.getElementById("root")).render(<StrictMode>
    <Provider store={store}>
      <ThemeProvider>
        <App />
      </ThemeProvider>
    </Provider>
  </StrictMode>);
