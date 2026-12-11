/**
 * Free Google Apps Script Web App to deliver DailyBite Admin OTP emails straight to your Gmail Inbox.
 * Setup:
 * 1. Open https://script.google.com -> New project -> paste this code.
 * 2. Click Deploy -> New deployment -> Select type: Web app.
 * 3. Execute as: Me | Who has access: Anyone -> Click Deploy & Authorize Gmail permission.
 * 4. Copy the Web App URL (https://script.google.com/macros/s/.../exec) and paste it inside DailyBite Admin.
 */
function doPost(e) {
  try {
    var data = JSON.parse(e.postData.contents);
    var to = (data.to || "").trim();
    var otp = (data.otp || "").trim();
    var appName = data.appName || "DailyBite Admin";
    var subject = data.subject || (appName + " — Password Reset OTP: " + otp);

    if (!to || !otp) {
      return ContentService
        .createTextOutput(JSON.stringify({ ok: false, error: "Missing recipient or OTP" }))
        .setMimeType(ContentService.MimeType.JSON);
    }

    var body = "Hello " + appName + ",\n\n"
      + "Your 6-digit verification OTP is: " + otp + "\n"
      + "Valid for 5 minutes.\n\n"
      + "If you did not request this password reset, please ignore this email.\n\n"
      + "— DailyBite Rajkot Security";

    MailApp.sendEmail({
      to: to,
      subject: subject,
      body: body,
      name: appName
    });

    return ContentService
      .createTextOutput(JSON.stringify({ ok: true }))
      .setMimeType(ContentService.MimeType.JSON);
  } catch (err) {
    return ContentService
      .createTextOutput(JSON.stringify({ ok: false, error: err.toString() }))
      .setMimeType(ContentService.MimeType.JSON);
  }
}
