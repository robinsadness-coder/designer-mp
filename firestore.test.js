const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const CUSTOMER_UID = "customer_001";
const SELLER_UID = "seller_001";
const AFFILIATOR_UID = "affiliator_001";
const ADMIN_UID = "admin_001";
const OTHER_UID = "other_999";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

async function seedRoles() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const t = pastDate(10000);
    await db.collection("users").doc(CUSTOMER_UID).set({
      uid: CUSTOMER_UID,
      displayName: "Alya Putri",
      email: "alya@example.com",
      role: "customer",
      accountStatus: "active",
      createdAt: t,
      updatedAt: t,
    });
    await db.collection("users").doc(SELLER_UID).set({
      uid: SELLER_UID,
      displayName: "Surya Pranata",
      email: "surya@example.com",
      role: "seller",
      accountStatus: "active",
      createdAt: t,
      updatedAt: t,
    });
    await db.collection("users").doc(AFFILIATOR_UID).set({
      uid: AFFILIATOR_UID,
      displayName: "Lina Stylist",
      email: "lina@example.com",
      role: "affiliator",
      accountStatus: "active",
      createdAt: t,
      updatedAt: t,
    });
    await db.collection("users").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      displayName: "Kurator Utama",
      email: "robinsadness@gmail.com",
      role: "super_admin",
      accountStatus: "active",
      createdAt: t,
      updatedAt: t,
    });
  });
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("products").where("status", "==", "active").get());
  await assertFails(unauthDb.collection("designer_profiles").where("status", "==", "approved").get());
  await assertFails(unauthDb.collection("users").doc(CUSTOMER_UID).get());
  await assertFails(unauthDb.collection("orders").get());
});

test("RBAC & PII protection: user registration and privilege escalation block", async () => {
  const t = pastDate();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID, { email: "alya@example.com", email_verified: true }).firestore();

  await assertSucceeds(
    customerDb.collection("users").doc(CUSTOMER_UID).set({
      uid: CUSTOMER_UID,
      displayName: "Alya Putri",
      email: "alya@example.com",
      role: "customer",
      accountStatus: "active",
      city: "Jakarta",
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertFails(
    testEnv.authenticatedContext(OTHER_UID, { email: "attacker@example.com", email_verified: true }).firestore()
      .collection("users").doc(OTHER_UID).set({
        uid: OTHER_UID,
        displayName: "Attacker",
        email: "attacker@example.com",
        role: "super_admin",
        accountStatus: "active",
        createdAt: t,
        updatedAt: t,
      })
  );

  await assertFails(
    customerDb.collection("users").doc(CUSTOMER_UID).update({
      role: "super_admin",
      updatedAt: pastDate(500),
    })
  );
});

test("Super Admin commission overrides per designer & per product", async () => {
  await seedRoles();
  const t = pastDate();
  const sellerDb = testEnv.authenticatedContext(SELLER_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "robinsadness@gmail.com", email_verified: true }).firestore();

  await assertSucceeds(
    sellerDb.collection("designer_profiles").doc("des_surya").set({
      ownerUid: SELLER_UID,
      brandName: "Surya Atelier",
      designerName: "Surya Pranata",
      tagline: "Sutera Nusantara Modern",
      bio: "Rumah mode haute couture yang memadukan tenun sutera klasik dengan potongan arsitektural.",
      originCity: "Jakarta",
      specialty: "Haute Couture & Silk",
      avatarUrl: "drawable://img_designer_atelier",
      bannerUrl: "drawable://img_hero_editorial",
      status: "pending",
      featuredRank: 0,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Seller cannot set defaultCommissionPercent directly
  await assertFails(
    sellerDb.collection("designer_profiles").doc("des_surya").update({
      defaultCommissionPercent: 25,
      updatedAt: pastDate(500),
    })
  );

  // Super Admin sets designer approval + designer commission override
  await assertSucceeds(
    adminDb.collection("designer_profiles").doc("des_surya").update({
      status: "approved",
      featuredRank: 1,
      defaultCommissionPercent: 14,
      updatedAt: pastDate(400),
    })
  );

  await assertSucceeds(
    sellerDb.collection("products").doc("prod_gown_01").set({
      designerId: "des_surya",
      sellerUid: SELLER_UID,
      designerName: "Surya Pranata",
      brandName: "Surya Atelier",
      title: "Gaun Malam Sutera Lipit",
      category: "Evening",
      description: "Gaun malam dengan lipit tangan presisi menggunakan sutera mulberry premium.",
      materials: "100% Mulberry Silk",
      priceIdr: 12500000,
      status: "active",
      totalStock: 6,
      imageUrls: ["drawable://img_fashion_evening"],
      sizes: ["S", "M"],
      colors: ["Champagne Gold"],
      variants: [{ sku: "SA-GM-S-CG", size: "S", color: "Champagne Gold", stock: 6 }],
      sizeGuide: { S: "LD 84 cm" },
      affiliateCommissionPercent: 10,
      featured: false,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Super Admin sets per-product commission override
  await assertSucceeds(
    adminDb.collection("products").doc("prod_gown_01").update({
      commissionPercentOverride: 18,
      affiliateCommissionPercent: 18,
      updatedAt: pastDate(300),
    })
  );
});

test("Checkout batch with shipping address, affiliate attribution, seller order progression, and admin commission status", async () => {
  await seedRoles();
  const t = pastDate(5000);
  const sellerDb = testEnv.authenticatedContext(SELLER_UID).firestore();
  const affiliatorDb = testEnv.authenticatedContext(AFFILIATOR_UID).firestore();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: "robinsadness@gmail.com", email_verified: true }).firestore();

  await sellerDb.collection("designer_profiles").doc("des_surya").set({
    ownerUid: SELLER_UID,
    brandName: "Surya Atelier",
    designerName: "Surya Pranata",
    tagline: "Sutera Nusantara",
    bio: "Rumah mode haute couture dengan keahlian draping presisi tinggi.",
    originCity: "Jakarta",
    specialty: "Evening Wear",
    avatarUrl: "drawable://img_designer_atelier",
    bannerUrl: "drawable://img_hero_editorial",
    status: "pending",
    featuredRank: 0,
    createdAt: t,
    updatedAt: t,
  });

  await sellerDb.collection("products").doc("prod_coat_01").set({
    designerId: "des_surya",
    sellerUid: SELLER_UID,
    designerName: "Surya Pranata",
    brandName: "Surya Atelier",
    title: "Mantel Kasmir Tailored",
    category: "Outerwear",
    description: "Mantel kasmir tailored dengan kerah terstruktur dan jahitan tangan.",
    materials: "100% Italian Cashmere",
    priceIdr: 18500000,
    status: "active",
    totalStock: 4,
    imageUrls: ["drawable://img_fashion_tailored"],
    sizes: ["M"],
    colors: ["Camel"],
    variants: [{ sku: "SA-MK-M-CM", size: "M", color: "Camel", stock: 4 }],
    sizeGuide: { M: "LD 96 cm" },
    affiliateCommissionPercent: 12,
    featured: false,
    createdAt: t,
    updatedAt: t,
  });

  // Affiliator creates designer-collection link and product link
  await assertSucceeds(
    affiliatorDb.collection("affiliate_links").doc("link_designer_01").set({
      affiliatorUid: AFFILIATOR_UID,
      code: "LINA-SURYA",
      targetType: "designer",
      designerId: "des_surya",
      productTitle: "Koleksi Surya Atelier",
      commissionPercent: 12,
      clickCount: 0,
      conversionCount: 0,
      active: true,
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertSucceeds(
    affiliatorDb.collection("affiliate_links").doc("link_lina_01").set({
      affiliatorUid: AFFILIATOR_UID,
      code: "LINA-ATELIER-12",
      targetType: "product",
      productId: "prod_coat_01",
      designerId: "des_surya",
      productTitle: "Mantel Kasmir Tailored",
      commissionPercent: 12,
      clickCount: 0,
      conversionCount: 0,
      active: true,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Atomic checkout batch with shipping address, fees, and pending commission
  const batch = customerDb.batch();
  batch.set(customerDb.collection("orders").doc("order_001"), {
    customerUid: CUSTOMER_UID,
    customerName: "Alya Putri",
    recipientName: "Alya Putri",
    shippingPhone: "08123456789",
    shippingAddress: "Jl. Senopati No. 88, Kebayoran Baru",
    shippingCity: "Jakarta Selatan",
    postalCode: "12190",
    sellerUids: [SELLER_UID],
    items: [
      {
        productId: "prod_coat_01",
        title: "Mantel Kasmir Tailored",
        brandName: "Surya Atelier",
        size: "M",
        color: "Camel",
        quantity: 1,
        unitPriceIdr: 18500000,
      },
    ],
    subtotalIdr: 18500000,
    shippingFeeIdr: 50000,
    serviceFeeIdr: 25000,
    totalIdr: 18575000,
    status: "pending_payment",
    affiliateCode: "LINA-ATELIER-12",
    affiliateLinkId: "link_lina_01",
    affiliatorUid: AFFILIATOR_UID,
    affiliateCommissionPercent: 12,
    affiliateCommissionIdr: 2220000,
    createdAt: pastDate(500),
    updatedAt: pastDate(500),
  });
  batch.set(customerDb.collection("affiliate_conversions").doc("conv_001"), {
    affiliateLinkId: "link_lina_01",
    affiliateCode: "LINA-ATELIER-12",
    affiliatorUid: AFFILIATOR_UID,
    orderId: "order_001",
    customerUid: CUSTOMER_UID,
    productId: "prod_coat_01",
    orderAmountIdr: 18500000,
    commissionPercent: 12,
    commissionIdr: 2220000,
    status: "pending",
    createdAt: pastDate(500),
    updatedAt: pastDate(500),
  });
  batch.update(customerDb.collection("affiliate_links").doc("link_lina_01"), {
    conversionCount: 1,
    updatedAt: pastDate(500),
  });
  await assertSucceeds(batch.commit());

  // Seller updates order status: confirmed -> packed -> shipped -> completed
  await assertSucceeds(
    sellerDb.collection("orders").doc("order_001").update({
      status: "confirmed",
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    sellerDb.collection("orders").doc("order_001").update({
      status: "packed",
      updatedAt: pastDate(300),
    })
  );
  await assertSucceeds(
    sellerDb.collection("orders").doc("order_001").update({
      status: "shipped",
      updatedAt: pastDate(200),
    })
  );
  await assertSucceeds(
    sellerDb.collection("orders").doc("order_001").update({
      status: "completed",
      updatedAt: pastDate(100),
    })
  );

  // Affiliator cannot self-approve commission status to paid
  await assertFails(
    affiliatorDb.collection("affiliate_conversions").doc("conv_001").update({
      status: "paid",
      updatedAt: pastDate(50),
    })
  );

  // Super Admin advances commission status: pending -> eligible -> paid
  await assertSucceeds(
    adminDb.collection("affiliate_conversions").doc("conv_001").update({
      status: "eligible",
      updatedAt: pastDate(40),
    })
  );
  await assertSucceeds(
    adminDb.collection("affiliate_conversions").doc("conv_001").update({
      status: "paid",
      updatedAt: pastDate(20),
    })
  );

  // Super Admin can list all orders platform-wide
  await assertSucceeds(adminDb.collection("orders").get());
  // Customer unfiltered list on orders fails
  await assertFails(customerDb.collection("orders").get());
});

test("Product reviews require completed order ownership, deterministic non-duplicate ID, and valid 1..5 rating", async () => {
  await seedRoles();
  const t = pastDate(5000);
  const sellerDb = testEnv.authenticatedContext(SELLER_UID).firestore();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  await sellerDb.collection("designer_profiles").doc("des_surya").set({
    ownerUid: SELLER_UID,
    brandName: "Surya Atelier",
    designerName: "Surya Pranata",
    tagline: "Sutera Nusantara",
    bio: "Rumah mode haute couture dengan keahlian draping presisi tinggi.",
    originCity: "Jakarta",
    specialty: "Evening Wear",
    avatarUrl: "drawable://img_designer_atelier",
    bannerUrl: "drawable://img_hero_editorial",
    status: "pending",
    featuredRank: 0,
    createdAt: t,
    updatedAt: t,
  });

  await sellerDb.collection("products").doc("prod_coat_01").set({
    designerId: "des_surya",
    sellerUid: SELLER_UID,
    designerName: "Surya Pranata",
    brandName: "Surya Atelier",
    title: "Mantel Kasmir Tailored",
    category: "Outerwear",
    description: "Mantel kasmir tailored dengan kerah terstruktur dan jahitan tangan.",
    materials: "100% Italian Cashmere",
    priceIdr: 18500000,
    status: "active",
    totalStock: 4,
    imageUrls: ["drawable://img_fashion_tailored"],
    sizes: ["M"],
    colors: ["Camel"],
    variants: [{ sku: "SA-MK-M-CM", size: "M", color: "Camel", stock: 4 }],
    sizeGuide: { M: "LD 96 cm" },
    affiliateCommissionPercent: 12,
    featured: false,
    createdAt: t,
    updatedAt: t,
  });

  // Cart item price spoofing is rejected
  await assertFails(
    customerDb.collection("carts").doc(CUSTOMER_UID).collection("items").doc("ci_fake").set({
      userId: CUSTOMER_UID,
      productId: "prod_coat_01",
      designerId: "des_surya",
      sellerUid: SELLER_UID,
      title: "Mantel Kasmir Tailored",
      brandName: "Surya Atelier",
      imageUrl: "drawable://img_fashion_tailored",
      selectedSize: "M",
      selectedColor: "Camel",
      quantity: 1,
      unitPriceIdr: 1000, // spoofed low price
      createdAt: t,
      updatedAt: t,
    })
  );

  // Order total mismatch is rejected
  await assertFails(
    customerDb.collection("orders").doc("order_tampered").set({
      customerUid: CUSTOMER_UID,
      customerName: "Alya Putri",
      recipientName: "Alya Putri",
      shippingPhone: "08123456789",
      shippingAddress: "Jl. Senopati No. 88",
      shippingCity: "Jakarta Selatan",
      postalCode: "12190",
      sellerUids: [SELLER_UID],
      items: [{ productId: "prod_coat_01", title: "Mantel", brandName: "Surya", size: "M", color: "Camel", quantity: 1, unitPriceIdr: 18500000 }],
      subtotalIdr: 18500000,
      shippingFeeIdr: 45000,
      serviceFeeIdr: 25000,
      totalIdr: 1000, // tampered total
      status: "pending_payment",
      createdAt: t,
      updatedAt: t,
    })
  );

  // Create shipped order first -> customer cannot review before completed
  await assertSucceeds(
    customerDb.collection("orders").doc("order_rev_01").set({
      customerUid: CUSTOMER_UID,
      customerName: "Alya Putri",
      recipientName: "Alya Putri",
      shippingPhone: "08123456789",
      shippingAddress: "Jl. Senopati No. 88",
      shippingCity: "Jakarta Selatan",
      postalCode: "12190",
      sellerUids: [SELLER_UID],
      items: [{ productId: "prod_coat_01", designerId: "des_surya", title: "Mantel Kasmir Tailored", brandName: "Surya Atelier", size: "M", color: "Camel", quantity: 1, unitPriceIdr: 18500000 }],
      subtotalIdr: 18500000,
      shippingFeeIdr: 45000,
      serviceFeeIdr: 25000,
      totalIdr: 18570000,
      status: "pending_payment",
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertFails(
    customerDb.collection("product_reviews").doc("rev_order_rev_01_prod_coat_01").set({
      orderId: "order_rev_01",
      productId: "prod_coat_01",
      designerId: "des_surya",
      customerUid: CUSTOMER_UID,
      customerName: "Alya Putri",
      rating: 5,
      comment: "Kualitas jahitan sangat rapi dan nyaman dikenakan.",
      verifiedPurchase: true,
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Seller marks order completed
  await assertSucceeds(
    sellerDb.collection("orders").doc("order_rev_01").update({
      status: "completed",
      updatedAt: pastDate(200),
    })
  );

  // Other user cannot submit review for customer's order
  await assertFails(
    otherDb.collection("product_reviews").doc("rev_order_rev_01_prod_coat_01").set({
      orderId: "order_rev_01",
      productId: "prod_coat_01",
      designerId: "des_surya",
      customerUid: OTHER_UID,
      customerName: "Bukan Pembeli",
      rating: 1,
      comment: "Ulasan palsu dari akun lain yang tidak membeli.",
      verifiedPurchase: true,
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Invalid rating (>5) rejected
  await assertFails(
    customerDb.collection("product_reviews").doc("rev_order_rev_01_prod_coat_01").set({
      orderId: "order_rev_01",
      productId: "prod_coat_01",
      designerId: "des_surya",
      customerUid: CUSTOMER_UID,
      customerName: "Alya Putri",
      rating: 6,
      comment: "Rating tidak valid melebihi lima bintang.",
      verifiedPurchase: true,
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Non-deterministic ID rejected (prevents duplicate review spam)
  await assertFails(
    customerDb.collection("product_reviews").doc("rev_custom_spam_id").set({
      orderId: "order_rev_01",
      productId: "prod_coat_01",
      designerId: "des_surya",
      customerUid: CUSTOMER_UID,
      customerName: "Alya Putri",
      rating: 5,
      comment: "Mencoba membuat ulasan duplikat dengan ID acak.",
      verifiedPurchase: true,
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Valid customer review on completed order succeeds
  await assertSucceeds(
    customerDb.collection("product_reviews").doc("rev_order_rev_01_prod_coat_01").set({
      orderId: "order_rev_01",
      productId: "prod_coat_01",
      designerId: "des_surya",
      customerUid: CUSTOMER_UID,
      customerName: "Alya Putri",
      rating: 5,
      comment: "Kasmirnya sangat halus dan siluet tailoring terasa mewah sekali.",
      verifiedPurchase: true,
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );
});
