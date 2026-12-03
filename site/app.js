(function () {
  const SCREENS = {
    inicio: {
      src: "screenshots/inicio.jpg",
      alt: "Tela inicial do MeuGasto com total gasto, compras, itens únicos e ações rápidas",
      caption: "<strong>Início:</strong> resumo mensal de gastos, ticket médio e acesso rápido ao leitor de NFC-e."
    },
    compras: {
      src: "screenshots/compras.jpg",
      alt: "Lista de compras registradas no MeuGasto com busca e filtros por categoria",
      caption: "<strong>Minhas Compras:</strong> histórico pesquisável com filtros por mercados, farmácias e postos."
    },
    relatorios: {
      src: "screenshots/relatorios.jpg",
      alt: "Relatórios do MeuGasto com gráfico de tendência por data e distribuição por mercado",
      caption: "<strong>Relatórios:</strong> evolução dos gastos ao longo do tempo e distribuição por estabelecimento."
    },
    comparador: {
      src: "screenshots/comparador.jpg",
      alt: "Comparador de preços do MeuGasto comparando duas opções por unidade de medida",
      caption: "<strong>Comparador de Preços:</strong> descubra qual embalagem compensa mais por kg, g, L, ml ou unidade."
    }
  };

  const STATES = [
    ["AC", "Acre", false], ["AL", "Alagoas", false], ["AP", "Amapá", false],
    ["AM", "Amazonas", false], ["BA", "Bahia", false], ["CE", "Ceará", false],
    ["DF", "Distrito Federal", false], ["ES", "Espírito Santo", "ready"], ["GO", "Goiás", false],
    ["MA", "Maranhão", false], ["MT", "Mato Grosso", false], ["MS", "Mato Grosso do Sul", false],
    ["MG", "Minas Gerais", false], ["PA", "Pará", false], ["PB", "Paraíba", false],
    ["PR", "Paraná", false], ["PE", "Pernambuco", "test"], ["PI", "Piauí", false],
    ["RJ", "Rio de Janeiro", "ready"], ["RN", "Rio Grande do Norte", false], ["RS", "Rio Grande do Sul", "ready"],
    ["RO", "Rondônia", false], ["RR", "Roraima", false], ["SC", "Santa Catarina", "test"],
    ["SP", "São Paulo", "test"], ["SE", "Sergipe", false], ["TO", "Tocantins", false]
  ];

  // Theme toggle
  const root = document.documentElement;
  const themeBtn = document.getElementById("theme-toggle");
  const themeIcon = document.getElementById("theme-icon");

  function applyTheme(theme) {
    root.setAttribute("data-theme", theme);
    if (themeIcon) themeIcon.textContent = theme === "dark" ? "☀️" : "🌙";
  }

  const savedTheme = localStorage.getItem("meugasto-theme");
  const systemDark = window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)").matches;
  applyTheme(savedTheme || (systemDark ? "dark" : "light"));

  if (themeBtn) {
    themeBtn.addEventListener("click", () => {
      const next = root.getAttribute("data-theme") === "dark" ? "light" : "dark";
      localStorage.setItem("meugasto-theme", next);
      applyTheme(next);
    });
  }

  // Screenshot tabs
  const tabs = document.querySelectorAll(".tab-card[data-screen]");
  const previewImg = document.getElementById("showcase-img");
  const previewCaption = document.getElementById("showcase-caption");

  tabs.forEach((tab) => {
    tab.addEventListener("click", () => {
      const key = tab.getAttribute("data-screen");
      const data = SCREENS[key];
      if (!data) return;

      tabs.forEach((t) => {
        t.classList.remove("active");
        t.setAttribute("aria-selected", "false");
      });
      tab.classList.add("active");
      tab.setAttribute("aria-selected", "true");

      if (previewImg) {
        previewImg.src = data.src;
        previewImg.alt = data.alt;
      }
      if (previewCaption) {
        previewCaption.innerHTML = data.caption;
      }
    });
  });

  // State coverage grid
  const ufGrid = document.getElementById("uf-grid");
  if (ufGrid) {
    const rank = { ready: 0, test: 1 };
    STATES.sort((a, b) => (rank[a[2]] ?? 2) - (rank[b[2]] ?? 2) || a[1].localeCompare(b[1], "pt-BR"));
    ufGrid.innerHTML = STATES.map(([uf, name, status]) => {
      const cls = status === "ready" ? "uf-chip supported" : status === "test" ? "uf-chip test" : "uf-chip";
      const label = status === "ready" ? "Funciona" : status === "test" ? "Em teste" : "Aguardando";
      return `<div class="${cls}" title="${name}"><span class="uf-code">${uf} · ${name}</span><span class="uf-status">${label}</span></div>`;
    }).join("");
  }

  // Latest release APK link (fails silently to releases/latest)
  fetch("https://api.github.com/repos/bashln/MeuGasto/releases/latest", {
    headers: { Accept: "application/vnd.github+json" }
  })
    .then((res) => (res.ok ? res.json() : null))
    .then((release) => {
      if (!release) return;
      const apk = Array.isArray(release.assets)
        ? release.assets.find((a) => typeof a.name === "string" && a.name.endsWith(".apk"))
        : null;
      const url = apk ? apk.browser_download_url : release.html_url;
      const tag = release.tag_name || "";

      ["header-download-btn", "hero-download-btn", "footer-download-btn"].forEach((id) => {
        const el = document.getElementById(id);
        if (el && url) el.href = url;
      });

      const heroBtn = document.getElementById("hero-download-btn");
      if (heroBtn && tag) {
        heroBtn.textContent = `Baixar APK (${tag})`;
      }

      const meta = document.getElementById("release-meta");
      if (meta && tag) {
        meta.textContent = `Versão mais recente: ${tag} · APK assinado via GitHub Releases`;
      }
    })
    .catch(() => {});
})();
