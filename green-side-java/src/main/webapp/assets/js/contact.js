const form = document.getElementById("contactForm");
const statusMsg = document.getElementById("statusMsg");
const button = document.getElementById("submitBtn");

form.addEventListener("submit", async function (e) {
  e.preventDefault();

  // Get values
  const name = document.getElementById("name").value.trim();
  const email = document.getElementById("email").value.trim();
  const message = document.getElementById("message").value.trim();

  // 🔴 STEP 4: VALIDATION
  if (!name || !email || !message) {
    statusMsg.innerText = "⚠️ All fields are required!";
    statusMsg.style.color = "red";
    return;
  }

  // Email format validation
  const emailPattern = /^[^ ]+@[^ ]+\.[a-z]{2,3}$/;

  if (!email.match(emailPattern)) {
    statusMsg.innerText = "⚠️ Enter a valid email!";
    statusMsg.style.color = "red";
    return;
  }

  try {
    // 🔵 STEP 5: LOADING STATE
    button.innerText = "Sending...";
    button.disabled = true;

    const res = await fetch("api/contact", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ name, email, message }),
    });

    // 🔴 STEP 6: HANDLE SERVER ERROR
    if (!res.ok) {
      throw new Error("Server failed");
    }

    const data = await res.json();

    // 🟢 SUCCESS
    statusMsg.innerText = "✅ Message sent successfully!";
    statusMsg.style.color = "green";

    form.reset();
  } catch (error) {
    console.error(error);

    statusMsg.innerText = "❌ Error sending message!";
    statusMsg.style.color = "red";
  } finally {
    // 🔵 RESET BUTTON
    button.innerText = "Send Message";
    button.disabled = false;
  }
});