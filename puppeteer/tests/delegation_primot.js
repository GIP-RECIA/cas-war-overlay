const cas = require("../cas.js");
const puppeteer = require('puppeteer');
const assert = require("assert");

(async () => {
    const browser = await puppeteer.launch(cas.browserOptions());

    try {
        const page = await cas.getPage(browser);
        const client = await page.createCDPSession();
        const casHost = "https://localhost:8443";
        const service = "http://localhost:8077/test"

        // Goto CAS login page
        await page.goto(`${casHost}/cas/login?idpId=primot-IdP&service=${service}`);

        // Enter credentials and validate
        await cas.typeCredentialsAndEnter(page, "test7", "test");
        await page.waitForNavigation();
        await page.waitForNetworkIdle();

        // Assert that TGC exists
        var pageContent = await page.content();
        await cas.verifyTGC(client);
        
        // Assert that attributes are from the second profile
        pageContent = await page.content();
        assert(pageContent.includes("<cas:user>5684645-aeaeadf-5684645-4555a5a4</cas:user>"));
        assert(pageContent.includes("<cas:customAttributNotInRepo>AAAA</cas:customAttributNotInRepo>"));
        assert(pageContent.includes("<cas:customAttributNotInRepo>BBBB</cas:customAttributNotInRepo>"));
        assert(pageContent.includes("<cas:uid>978-64684-feeagag54-8465</cas:uid>"));

        process.exit(0)

    } catch (e) {
        cas.loge(e);
        process.exit(1)
    } finally {
        await browser.close();
    }
})();
