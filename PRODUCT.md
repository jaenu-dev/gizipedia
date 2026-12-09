# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Stack

Kotlin, Jetpack Compose, Material 3, MVVM + Repository (existing Android Studio scaffold, AGP 9, package `id.ac.uii.gizipedia`). Room + DataStore locally, Retrofit for Open Food Facts, CameraX + ML Kit for barcode and OCR, Firebase (Auth, Firestore, Storage, App Check, AI Logic) for accounts, contributions and the food-photo feature.

## Users

- Students and kos residents (18–24) in Indonesia buying snacks at minimarkets, canteens and warungs; they decide in seconds, one hand holding the product, often in poor light.
- People with food allergies, or parents of allergic children, who need a fast, unmissable warning before buying or eating.
- A small admin/curator team that verifies user-contributed products and maintains the ingredient rule list.

## Product Purpose

GiziPedia shows the **indication** of halal-critical ingredients, allergens and nutrition for food, via three paths: barcode scan (Open Food Facts + verified contributions), ingredient-label scan (on-device OCR + rule engine), and unlabeled food (Tanya Penjual question lists + TKPI-based estimates). Success: the user knows within ~10 seconds whether a labeled product contains ingredients worth worrying about, and has something concrete to ask a vendor when there is no label.

## Positioning

It keeps helping when the food has no label: Tanya Penjual turns an unlabeled bowl of bakso into specific, polite questions for the seller. It names each flagged ingredient and the reason, rather than issuing a verdict.

## Operating Context

Used standing at a shelf or a street cart, indoors under fluorescent light or outdoors at night. Demoed from a laptop via Android Studio (emulator or USB phone); not distributed through Play Store for now. Bahasa Indonesia UI.

## Capabilities and Constraints

- The app never declares a product "halal", "aman" or "bebas alergen"; results are three indication levels (Ada bahan haram / Perlu dicek / Tidak ditemukan bahan kritis pada teks) plus allergen levels, always with icon + text, never colour alone.
- The official halal logo is never used; certificate checks link out to BPJPH.
- Allergy profile and history stay on the device.
- The food-photo recognition (Gemini) is built by a separate team member; this app ships its screen and interface seam.
- Full specification: the team's Claude Doc "GiziPedia — Dokumen Spesifikasi Proyek" (PRD, SRS, FSD S-01..S-18, workflows, technical design, rule list, test plan).

## Brand Commitments

Name "GiziPedia" (Gizi + Pedia: an encyclopedia of nutrition, halal and allergens). Tagline from the team's slides: "Ensiklopedia gizi, halal, dan alergen di genggamanmu." No logo exists yet.

## Evidence on Hand

No real user data, testimonials or partner logos. Ingredient rule list is a draft pending validation; TKPI data source not yet secured. Nothing may be fabricated as real.

## Product Principles

1. Indication, never verdict: show what was found and why.
2. Warnings for the user's own allergens outrank everything else on screen.
3. Works one-handed in seconds; the camera is the front door.
4. Respect the seller and the UMKM: neutral, polite language; every flag carries its reason and a way to report errors.
5. Private by default: health data stays on the phone.

## Accessibility & Inclusion

TalkBack labels on every control, 48 dp targets, contrast ≥ 4.5:1, layouts that survive 200% font scale, status never conveyed by colour alone.
