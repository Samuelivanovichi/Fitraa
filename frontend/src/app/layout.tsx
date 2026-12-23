import type { Metadata, Viewport } from "next";
import {
  Barlow_Condensed,
  JetBrains_Mono,
  Space_Grotesk,
} from "next/font/google";
import { PwaRegistrar } from "@/components/PwaRegistrar";
import { AppearanceProvider } from "@/contexts/AppearanceContext";
import { AuthProvider } from "@/contexts/AuthContext";
import { LanguageProvider } from "@/contexts/LanguageContext";
import "./globals.css";

const barlowCondensed = Barlow_Condensed({
  subsets: ["latin"],
  weight: ["600", "700", "800"],
  variable: "--font-display",
  display: "swap",
});

const spaceGrotesk = Space_Grotesk({
  subsets: ["latin"],
  weight: ["400", "500", "600", "700"],
  variable: "--font-sans",
  display: "swap",
});

const jetbrainsMono = JetBrains_Mono({
  subsets: ["latin"],
  weight: ["400", "500", "600", "700"],
  variable: "--font-mono",
  display: "swap",
});

export const viewport: Viewport = {
  width: "device-width",
  initialScale: 1,
  maximumScale: 5,
  viewportFit: "cover",
  themeColor: [
    { media: "(prefers-color-scheme: dark)", color: "#08080A" },
    { media: "(prefers-color-scheme: light)", color: "#F4F4F5" },
  ],
};

export const metadata: Metadata = {
  title: "FITRAA — Performance Lab",
  description:
    "Laboratório de prescrição científica, execução diária adaptativa, calendário anual e telemetria de evolução.",
  manifest: "/manifest.webmanifest",
  appleWebApp: {
    capable: true,
    statusBarStyle: "black-translucent",
    title: "FITRAA",
  },
  icons: {
    icon: [
      { url: "/favicon.svg", type: "image/svg+xml" },
      { url: "/icons/icon-192.png", sizes: "192x192", type: "image/png" },
      { url: "/icons/icon-512.png", sizes: "512x512", type: "image/png" },
    ],
    apple: [
      { url: "/icons/icon-192.png", sizes: "192x192", type: "image/png" },
    ],
  },
};

// Restore themeMode, data-accent, data-theme-preset, and html[lang] before first paint (zero flash)
const THEME_INIT_SCRIPT = `(function(){try{var t=localStorage.getItem("fitraa-theme");var d=t!=="light"&&t!=="LIGHT";document.documentElement.classList.toggle("dark",d);var a=localStorage.getItem("fitraa-accent");var valid=["CRIMSON","WHITE","ORANGE","PURPLE","EMERALD","BLUE","GOLD","TEAL","ROSE","SLATE","SAGE"];document.documentElement.setAttribute("data-accent",valid.indexOf(a)!==-1?a:"CRIMSON");var p=localStorage.getItem("fitraa-theme-preset");var validP=["DEFAULT","IMPERIAL_SALON","EMERALD_REALM","DEEP_ABYSS","DESERT_ALCHEMY","TIME_LABYRINTH","REACTOR_ZONE","SCARLET_DOMAIN","PHANTOM_VIOLET","STEEL_AURA","STELLAR_GOLD","URBAN_WEB","NOCTURNE_VELVET","GILDED_ROSE"];document.documentElement.setAttribute("data-theme-preset",validP.indexOf(p)!==-1?p:"DEFAULT");var l=localStorage.getItem("fitraa-lang");if(l==="pt-BR"||l==="en"||l==="es"){document.documentElement.lang=l;}}catch(e){document.documentElement.classList.add("dark");document.documentElement.setAttribute("data-accent","CRIMSON");document.documentElement.setAttribute("data-theme-preset","DEFAULT");}})();`;

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html
      lang="pt-BR"
      className={`dark ${barlowCondensed.variable} ${spaceGrotesk.variable} ${jetbrainsMono.variable}`}
      suppressHydrationWarning
    >
      <head>
        <script dangerouslySetInnerHTML={{ __html: THEME_INIT_SCRIPT }} />
      </head>
      <body className="font-sans antialiased bg-canvas text-ink selection:bg-accent selection:text-accent-fg">
        <PwaRegistrar />
        <AuthProvider>
          <LanguageProvider>
            <AppearanceProvider>{children}</AppearanceProvider>
          </LanguageProvider>
        </AuthProvider>
      </body>
    </html>
  );
}
