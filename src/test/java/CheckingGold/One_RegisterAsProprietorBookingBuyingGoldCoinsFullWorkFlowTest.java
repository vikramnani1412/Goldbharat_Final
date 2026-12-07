package CheckingGold;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.events.EventFiringDecorator;
import org.openqa.selenium.support.events.WebDriverListener;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Listeners;
import org.testng.annotations.Test;

import com.goldbharath.genericutilities.DriverHolder;
import com.goldbharath.genericutilities.ExcelFileUtility;
import com.goldbharath.genericutilities.ListenersImplementationClassWithoutBaseClass;
import com.goldbharath.genericutilities.PropertyFileUtility;
import com.goldbharath.genericutilities.WebDriverUtility;
import com.goldbharath.objectrepository.admin.BusinessInformationPage;
import com.goldbharath.objectrepository.admin.DistributorDetailsPage;
import com.goldbharath.objectrepository.admin.LogoutPage;
import com.goldbharath.objectrepository.admin.ManageDistributorPage;
import com.goldbharath.objectrepository.admin.ManageOrdersPage;
import com.goldbharath.objectrepository.user.BookGoldPage;
import com.goldbharath.objectrepository.user.BuildYourGoldCoinCombinationPage;
import com.goldbharath.objectrepository.user.DashboardPage;
import com.goldbharath.objectrepository.user.GoldCoinsOrdersHistoryPage;
import com.goldbharath.objectrepository.user.KycAsProprietorPage;
import com.goldbharath.objectrepository.user.LoginPage;
import com.goldbharath.objectrepository.user.RegisterPage;
import com.goldbharath.objectrepository.user.ReviewYourGoldOrderPage;
import com.goldbharath.objectrepository.user.UpdateDeliveryDetailsPage;
import com.goldbharath.objectrepository.user.UploadTransactionDetailsForGoldCoinsPage;
import com.goldbharath.objectrepository.user.UserProfilePage;
import com.goldbharath.objectrepository.user.WelcomePage;
import com.goldbharath.objectrepository.user.whatWouldYouLikeToBuyPage;

import io.github.bonigarcia.wdm.WebDriverManager;

@Listeners(ListenersImplementationClassWithoutBaseClass.class)
public class One_RegisterAsProprietorBookingBuyingGoldCoinsFullWorkFlowTest {

    WebDriverUtility wUtil = new WebDriverUtility();
    PropertyFileUtility pUtil = new PropertyFileUtility();
    ExcelFileUtility eUtil = new ExcelFileUtility();

    private WebDriver driver;
    private static String registeredMobileNumber;
    private static String OrderID;

    private static final String SHEET_NAME = "Sheet1";
    private static final int WAIT_TIME = 30;

    // ------------------------------------------------------------------
    // Screen independence (automatic)
    //
    // The browser is maximized to the REAL screen and the real viewport is
    // read back from the browser. If the screen is narrower than
    // MIN_LAYOUT_W, the page is rendered at MIN_LAYOUT_W and scaled down to
    // fit the window, so the desktop layout is kept AND everything stays
    // visible on screen.
    //
    // Override from the command line if needed:
    //   -Dlayout.minwidth=1280   (width below which scale-down kicks in)
    //   -Dlayout.minwidth=0      (turn off scale-down, plain maximized window)
    //   -Dheadless=true          (best for CI, fixed at 1920x1080)
    //   -Dhighlight=false        (turn off red highlight)
    //   -Dhighlight.ms=800       (slower highlight, easier to follow)
    // ------------------------------------------------------------------
    private static final boolean HEADLESS = Boolean.parseBoolean(System.getProperty("headless", "false"));

    // Below this width the site switches to its mobile/collapsed layout, so we zoom out instead.
    private static final int MIN_LAYOUT_W = Integer.getInteger("layout.minwidth", 1366);

    // Red outline on the element being clicked / typed into
    private static final boolean HIGHLIGHT = Boolean.parseBoolean(System.getProperty("highlight", "true"));
    private static final int HIGHLIGHT_MS = Integer.getInteger("highlight.ms", 400);

    private static boolean driverBinaryReady = false;

    // Browser Utilities

    private static synchronized void prepareDriverBinary() {
        if (driverBinaryReady) {
            return;
        }
        try {
            WebDriverManager.chromedriver().setup();
        } catch (Exception e) {
            // Offline / corporate proxy: fall back to Selenium Manager or a chromedriver on PATH
            System.out.println("WebDriverManager failed (" + e.getMessage() + "). Falling back to Selenium Manager.");
        }
        driverBinaryReady = true;
    }

    private WebDriver createChromeDriver() {
        closeBrowser();   // never leave an old browser behind
        prepareDriverBinary();

        // Pass 1: scale factor 1 => Chrome ignores Windows 125%/150% display scaling,
        // so the viewport equals the real physical screen width (e.g. 1920 on a Full HD laptop).
        ChromeDriver rawDriver = launchChrome(1.0);

        // Pass 2 (only on really small physical screens): relaunch with a smaller scale factor
        // so the desktop layout (MIN_LAYOUT_W) still fits the screen. No CDP emulation is used,
        // so clicks always land on the right element.
        if (!HEADLESS && MIN_LAYOUT_W > 0) {
            int w = viewportWidth(rawDriver);
            System.out.println("Detected viewport width: " + w);
            if (w > 0 && w < MIN_LAYOUT_W) {
                double factor = Math.round(((double) w / MIN_LAYOUT_W) * 100.0) / 100.0;
                System.out.println("Narrow screen: relaunching with scale factor " + factor
                        + " so the " + MIN_LAYOUT_W + "px layout fits.");
                try {
                    rawDriver.quit();
                } catch (Exception ignored) {
                    // already closed
                }
                rawDriver = launchChrome(factor);
            }
        }

        // Wrap the driver so every click/sendKeys is highlighted on screen
        WebDriver finalDriver = HIGHLIGHT
                ? new EventFiringDecorator<WebDriver>(new HighlightListener(rawDriver)).decorate(rawDriver)
                : rawDriver;

        DriverHolder.set(finalDriver);
        return finalDriver;
    }

    private ChromeDriver launchChrome(double scaleFactor) {
        ChromeOptions options = new ChromeOptions();
        options.addArguments(
                "--disable-gpu",
                "--force-device-scale-factor=" + scaleFactor,
                "--disable-notifications", "--disable-popup-blocking", "--disable-infobars",
                "--no-first-run", "--no-default-browser-check",
                "--disable-search-engine-choice-screen");

        options.addArguments(
                "--disable-features=HttpsUpgrades,HttpsFirstBalancedModeAutoEnable,HttpsFirstModeV2ForEngagedSites",
                "--unsafely-treat-insecure-origin-as-secure=http://stg.goldbharat.com");

        if (HEADLESS) {
            // No physical screen in headless mode, so use a standard desktop size
            options.addArguments("--headless=new", "--window-size=1920,1080");
        } else {
            options.addArguments("--start-maximized");
        }

        Map<String, Object> prefs = new HashMap<>();
        prefs.put("https_first_mode_enabled", false);
        prefs.put("credentials_enable_service", false);
        prefs.put("profile.password_manager_enabled", false);
        options.setExperimentalOption("prefs", prefs);

        ChromeDriver webDriver = new ChromeDriver(options);

        webDriver.manage().timeouts().implicitlyWait(Duration.ofSeconds(5));
        webDriver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(90));
        webDriver.manage().timeouts().scriptTimeout(Duration.ofSeconds(30));

        try {
            if (HEADLESS) {
                webDriver.manage().window().setSize(new Dimension(1920, 1080));
            } else {
                webDriver.manage().window().maximize();
            }
        } catch (WebDriverException e) {
            System.out.println("Could not size window: " + e.getMessage());
        }

        return webDriver;
    }

    private int viewportWidth(ChromeDriver webDriver) {
        try {
            return ((Number) webDriver.executeScript("return window.innerWidth;")).intValue();
        } catch (Exception e) {
            return -1;
        }
    }

    /** Highlights the element before every click / typing so the running action is visible. */
    public static class HighlightListener implements WebDriverListener {
        private final JavascriptExecutor js;

        public HighlightListener(JavascriptExecutor js) {
            this.js = js;
        }

        @Override
        public void beforeClick(WebElement element) {
            highlight(element);
        }

        @Override
        public void beforeSendKeys(WebElement element, CharSequence... keysToSend) {
            highlight(element);
        }

        private void highlight(WebElement element) {
            try {
                js.executeScript(
                        "arguments[0].scrollIntoView({block:'center', inline:'center'});"
                      + "arguments[0].__oldStyle = arguments[0].style.cssText;"
                      + "arguments[0].style.outline='3px solid red';"
                      + "arguments[0].style.outlineOffset='2px';", element);
                Thread.sleep(HIGHLIGHT_MS);
                js.executeScript("arguments[0].style.cssText = arguments[0].__oldStyle || '';", element);
            } catch (Exception ignored) {
                // highlighting is cosmetic; never fail a test because of it
            }
        }
    }

    private void waitForPageLoad() {
        new WebDriverWait(driver, Duration.ofSeconds(WAIT_TIME))
                .until(webDriver -> ((JavascriptExecutor) webDriver)
                        .executeScript("return document.readyState").equals("complete"));
    }

    /**
     * Scrolls the element into the middle of the screen and clicks it. If something still
     * covers it (sticky header, toast, overlay) or it goes stale, falls back to a JS click.
     */
    private void safeClick(WebElement element) {
        try {
            ((JavascriptExecutor) driver).executeScript(
                    "arguments[0].scrollIntoView({block:'center', inline:'center'});", element);
            new WebDriverWait(driver, Duration.ofSeconds(WAIT_TIME))
                    .until(ExpectedConditions.elementToBeClickable(element));
            element.click();
        } catch (WebDriverException e) {
            System.out.println("Normal click failed (" + e.getClass().getSimpleName() + "), using JS click.");
            ((JavascriptExecutor) driver).executeScript("arguments[0].click();", element);
        }
    }

    private void clickRegisterButton() {
        By registerButton = By.xpath("//button[normalize-space()='Register']");
        WebElement button = new WebDriverWait(driver, Duration.ofSeconds(WAIT_TIME))
                .until(ExpectedConditions.presenceOfElementLocated(registerButton));
        safeClick(button);
    }

    // Test Data Provider

    @DataProvider(name = "mobileNumbers")
    public Object[][] mobileNumbers() throws Exception {
        List<String> mobileNumbers = new ArrayList<>();

        for (int row = 10; row <= 29; row++) {
            String mobileNumber = eUtil.readDataFromExcel(SHEET_NAME, row, 1);

            if (mobileNumber != null && !mobileNumber.trim().isEmpty()) {
                mobileNumbers.add(mobileNumber.trim());
                System.out.println("Excel Row " + row + " : " + mobileNumber.trim());
            }
        }

        if (mobileNumbers.isEmpty()) {
            throw new Exception("No mobile numbers found in Excel rows 10 to 29.");
        }

        return new Object[][] { { mobileNumbers } };
    }

    // Test 1: User Registration

    @Test(priority = 1, dataProvider = "mobileNumbers")
    public void RegisteringToGoldbharathTest(List<String> mobileNumbers) throws Exception {
        System.out.println("\n========== TEST 1: USER REGISTRATION ==========");

        String businessName = eUtil.readDataFromExcel(SHEET_NAME, 1, 1);
        String personName = eUtil.readDataFromExcel(SHEET_NAME, 2, 1);
        String email = eUtil.readDataFromExcel(SHEET_NAME, 3, 1);
        String date = eUtil.readDataFromExcel(SHEET_NAME, 5, 1);
        String pincode = eUtil.readDataFromExcel(SHEET_NAME, 6, 1);
        String address = eUtil.readDataFromExcel(SHEET_NAME, 7, 1);
        String userUrl = pUtil.readDataFromPropertyFile("userurl");

        driver = createChromeDriver();

        driver.get(userUrl);
        waitForPageLoad();
        clickRegisterButton();

        RegisterPage registerPage = new RegisterPage(driver);

        registeredMobileNumber = registerPage.registeringToGoldbharathApplication(
                driver, businessName, personName, email, mobileNumbers, date, pincode, address);

        Assert.assertNotNull(registeredMobileNumber, "Registered mobile number is NULL.");
        Assert.assertFalse(registeredMobileNumber.trim().isEmpty(), "Registered mobile number is EMPTY.");

        System.out.println("Registration successful. Mobile: " + registeredMobileNumber);
        // browser is closed in closeBrowser() (@AfterMethod)
    }

    // Test 2: User Login and Proprietor KYC

    @Test(priority = 2, dependsOnMethods = "RegisteringToGoldbharathTest")
    public void loginUpdatingKycTest() throws Exception {
        System.out.println("\n========== TEST 2: LOGIN AND PROPRIETOR KYC ==========");

        requireMobile();

        String proprietorName = eUtil.readDataFromExcel(SHEET_NAME, 34, 2);
        String proprietorPan = eUtil.readDataFromExcel(SHEET_NAME, 35, 2);
        String gstNumber = eUtil.readDataFromExcel(SHEET_NAME, 36, 2);
        String bankName = eUtil.readDataFromExcel(SHEET_NAME, 37, 2);
        String accountNumber = eUtil.readDataFromExcel(SHEET_NAME, 38, 2);
        String ifscCode = eUtil.readDataFromExcel(SHEET_NAME, 39, 2);
        String accountHolderName = eUtil.readDataFromExcel(SHEET_NAME, 40, 2);
        String userUrl = pUtil.readDataFromPropertyFile("userurl");
        String OTP = pUtil.readDataFromPropertyFile("userotp");

        driver = createChromeDriver();

        driver.get(userUrl);
        waitForPageLoad();

        new WelcomePage(driver).clickOnLoginLink();
        new LoginPage(driver).LoginToApplication(driver, registeredMobileNumber, OTP);
        waitForPageLoad();

        new DashboardPage(driver).clickOnUserProfileImageAndLogoutLink(driver);
        new UserProfilePage(driver).clickOnKycLink();

        new KycAsProprietorPage(driver).proprietorKyc(driver, proprietorName, proprietorPan, gstNumber,
                bankName, accountNumber, ifscCode, accountHolderName);

        System.out.println("KYC completed successfully. Mobile: " + registeredMobileNumber);
    }

    // Test 3: Admin rejects distributor KYC

    @Test(priority = 3, dependsOnMethods = "loginUpdatingKycTest")
    public void loginToAdminRejectingDistributorKycTest() throws Exception {
        System.out.println("\n========== TEST 3: ADMIN Rejecting DISTRIBUTOR Kyc FLOW ==========");

        requireMobile();

        String adminUrl = pUtil.readDataFromPropertyFile("adminurl");
        String username = pUtil.readDataFromPropertyFile("adminusername");
        String password = pUtil.readDataFromPropertyFile("adminpassword");
        String ownerName = eUtil.readDataFromExcel(SHEET_NAME, 34, 2);
        String goldLimit = eUtil.readDataFromExcel(SHEET_NAME, 48, 1);
        String silverLimit = eUtil.readDataFromExcel(SHEET_NAME, 49, 1);

        Assert.assertNotNull(goldLimit, "Gold limit is NULL in Excel.");
        Assert.assertFalse(goldLimit.trim().isEmpty(), "Gold limit is EMPTY in Excel.");
        Assert.assertNotNull(silverLimit, "Silver limit is NULL in Excel.");
        Assert.assertFalse(silverLimit.trim().isEmpty(), "Silver limit is EMPTY in Excel.");

        driver = createChromeDriver();

        driver.get(adminUrl);
        waitForPageLoad();

        new com.goldbharath.objectrepository.admin.LoginPage(driver).loginToAdmin(username, password);
        waitForPageLoad();

        com.goldbharath.objectrepository.admin.DashboardPage adminDashboardPage =
                new com.goldbharath.objectrepository.admin.DashboardPage(driver);

        new WebDriverWait(driver, Duration.ofSeconds(WAIT_TIME))
                .until(ExpectedConditions.elementToBeClickable(adminDashboardPage.getAllDistributorLnk())).click();

        ManageDistributorPage manageDistributorPage = new ManageDistributorPage(driver);
        manageDistributorPage.clickOnRecentlyRegisteredAndKycCompletedDistributor(
                driver, registeredMobileNumber, ownerName);

        new DistributorDetailsPage(driver).rejectingDistributorKycDetails();

        Thread.sleep(2000);
        manageDistributorPage.clickOnDistributorNameBasedOnMobileNumber(driver, registeredMobileNumber);

        Thread.sleep(2000);
        new DistributorDetailsPage(driver).checkingRejectedStatus(driver);

        Thread.sleep(2000);
    }

    // Test 4: Distributor updates the rejected KYC

    @Test(priority = 4, dependsOnMethods = "loginToAdminRejectingDistributorKycTest")
    public void loginUpdatingRejectedKycTest() throws Exception {
        System.out.println("\n========== TEST 4: Distributor LOGIN AND Updating Rejected PROPRIETOR KYC ==========");

        requireMobile();

        String proprietorName = eUtil.readDataFromExcel(SHEET_NAME, 34, 2);
        String proprietorPan = eUtil.readDataFromExcel(SHEET_NAME, 35, 2);
        String gstNumber = eUtil.readDataFromExcel(SHEET_NAME, 36, 2);
        String bankName = eUtil.readDataFromExcel(SHEET_NAME, 37, 2);
        String accountNumber = eUtil.readDataFromExcel(SHEET_NAME, 38, 2);
        String ifscCode = eUtil.readDataFromExcel(SHEET_NAME, 39, 2);
        String accountHolderName = eUtil.readDataFromExcel(SHEET_NAME, 40, 2);
        String userUrl = pUtil.readDataFromPropertyFile("userurl");
        String OTP = pUtil.readDataFromPropertyFile("userotp");

        driver = createChromeDriver();

        driver.get(userUrl);
        waitForPageLoad();

        new WelcomePage(driver).clickOnLoginLink();
        new LoginPage(driver).LoginToApplication(driver, registeredMobileNumber, OTP);
        waitForPageLoad();

        new DashboardPage(driver).clickOnUserProfileImageAndLogoutLink(driver);
        new UserProfilePage(driver).clickOnKycLink();

        new KycAsProprietorPage(driver).proprietorKycAfterRejecting(driver, proprietorName, proprietorPan,
                gstNumber, bankName, accountNumber, ifscCode, accountHolderName);

        System.out.println("KYC completed successfully. Mobile: " + registeredMobileNumber);
    }

    // Test 5: Admin KYC approval and Gold/Silver limits

    @Test(priority = 5, dependsOnMethods = "loginUpdatingRejectedKycTest")
    public void loginToAdminApproveKycAndGivingGoldAndSilverLimitTest() throws Exception {
        System.out.println("\n========== TEST 5: ADMIN accepting DISTRIBUTOR Kyc FLOW ==========");

        requireMobile();

        String adminUrl = pUtil.readDataFromPropertyFile("adminurl");
        String username = pUtil.readDataFromPropertyFile("adminusername");
        String password = pUtil.readDataFromPropertyFile("adminpassword");
        String ownerName = eUtil.readDataFromExcel(SHEET_NAME, 34, 2);
        String goldLimit = eUtil.readDataFromExcel(SHEET_NAME, 48, 1);
        String silverLimit = eUtil.readDataFromExcel(SHEET_NAME, 49, 1);

        Assert.assertNotNull(goldLimit, "Gold limit is NULL in Excel.");
        Assert.assertFalse(goldLimit.trim().isEmpty(), "Gold limit is EMPTY in Excel.");
        Assert.assertNotNull(silverLimit, "Silver limit is NULL in Excel.");
        Assert.assertFalse(silverLimit.trim().isEmpty(), "Silver limit is EMPTY in Excel.");

        driver = createChromeDriver();

        driver.get(adminUrl);
        waitForPageLoad();

        new com.goldbharath.objectrepository.admin.LoginPage(driver).loginToAdmin(username, password);
        waitForPageLoad();

        com.goldbharath.objectrepository.admin.DashboardPage adminDashboardPage =
                new com.goldbharath.objectrepository.admin.DashboardPage(driver);

        new WebDriverWait(driver, Duration.ofSeconds(WAIT_TIME))
                .until(ExpectedConditions.elementToBeClickable(adminDashboardPage.getAllDistributorLnk())).click();

        ManageDistributorPage manageDistributorPage = new ManageDistributorPage(driver);
        manageDistributorPage.clickOnRecentlyRegisteredAndKycCompletedDistributor(
                driver, registeredMobileNumber, ownerName);

        new DistributorDetailsPage(driver).acceptingDistributorKycDetails();

        manageDistributorPage.clickOnRecentlyRegisteredDistributorEditButton(driver, registeredMobileNumber);

        new BusinessInformationPage(driver).editingAndGivingSilverAndGoldLimit(silverLimit, goldLimit);

        System.out.println("Admin flow completed successfully.");
        System.out.println("Mobile: " + registeredMobileNumber);
        System.out.println("Owner: " + ownerName);
        System.out.println("Gold Limit: " + goldLimit);
        System.out.println("Silver Limit: " + silverLimit);

        Thread.sleep(2000);
        new LogoutPage(driver).logoutOfApplication();
    }

    // Test 6: Distributor Gold Booking

    @Test(priority = 6, dependsOnMethods = "loginToAdminApproveKycAndGivingGoldAndSilverLimitTest")
    public void distributorBookingGoldTest() throws Exception {
        System.out.println("\n========== TEST 6: DISTRIBUTOR GOLD BOOKING ==========");

        requireMobile();

        String userUrl = pUtil.readDataFromPropertyFile("userurl");
        String OTP = pUtil.readDataFromPropertyFile("userotp");

        driver = createChromeDriver();

        driver.get(userUrl);
        waitForPageLoad();

        new WelcomePage(driver).clickOnLoginLink();
        new LoginPage(driver).LoginToApplication(driver, registeredMobileNumber, OTP);
        waitForPageLoad();

        new DashboardPage(driver).clickOnBookGoldBtn(driver);
        Thread.sleep(2000);

        new BookGoldPage(driver).fetchingGoldLivePriceAndBookingGold(driver);

        System.out.println("Gold booking completed. Mobile: " + registeredMobileNumber);
    }

    // Test 7: Distributor Gold Purchase and Payment Document Upload

    @Test(priority = 7, dependsOnMethods = "distributorBookingGoldTest")
    public void distributorBuyingGoldTest() throws Exception {
        String serialNo = "1";
        String transactionImage = System.getProperty("user.dir")
                + "/src/test/resources/assets/Customer_Transaction_History_Report_Example.png";
        String transactionIdNum = eUtil.readDataFromExcel("User", 1, 0);

        System.out.println("\n========== TEST 7: DISTRIBUTOR GOLD BUYING ==========");

        requireMobile();

        String userUrl = pUtil.readDataFromPropertyFile("userurl");
        String OTP = pUtil.readDataFromPropertyFile("userotp");

        driver = createChromeDriver();

        driver.get(userUrl);
        waitForPageLoad();

        new WelcomePage(driver).clickOnLoginLink();
        new LoginPage(driver).LoginToApplication(driver, registeredMobileNumber, OTP);
        waitForPageLoad();

        Thread.sleep(2000);

        new DashboardPage(driver).clickOnBuyGoldBtn(driver);
        Thread.sleep(2000);

        safeClick(new whatWouldYouLikeToBuyPage(driver).getGoldCoinsEle());
        Thread.sleep(2000);

        BuildYourGoldCoinCombinationPage bPage = new BuildYourGoldCoinCombinationPage(driver);
        bPage.increaseGoldGramsAccToWeight(driver, "1", 1);
        bPage.increaseGoldGramsAccToWeight(driver, "2", 2);
        bPage.increaseGoldGramsAccToWeight(driver, "5", 1);
        bPage.increaseGoldGramsAccToWeight(driver, "10", 2);
        bPage.increaseGoldGramsAccToWeight(driver, "20", 1);
        bPage.increaseGoldGramsAccToWeight(driver, "50", 1);
        bPage.increaseGoldGramsAccToWeight(driver, "100", 1);

        Thread.sleep(2000);
        safeClick(bPage.getContinueBtn());
        Thread.sleep(2000);

        new ReviewYourGoldOrderPage(driver).takeAllDetailsAndClickProceedBtn(driver);
        Thread.sleep(2000);

        GoldCoinsOrdersHistoryPage gPage = new GoldCoinsOrdersHistoryPage(driver);
        gPage.GetAllOrderDetailsBasedOnSerialNo(driver, serialNo);
        Thread.sleep(2000);

        OrderID = gPage.GetOrderIdBasedOnSerialNo(driver, serialNo);

        if (OrderID == null || OrderID.trim().isEmpty()) {
            throw new Exception("Order ID was not captured from Test 7.");
        }

        OrderID = OrderID.trim();
        System.out.println("Test 7 Order ID generated: " + OrderID);

        gPage.clickOnUpdatePaymentDocumentBtnBasedOnOrderID(driver, OrderID);
        Thread.sleep(2000);

        new UploadTransactionDetailsForGoldCoinsPage(driver)
                .uploadingTransactionDetails(transactionImage, transactionIdNum);
        Thread.sleep(2000);

        gPage.successMsgValidation(driver, OrderID);

        System.out.println("Gold purchase and payment document upload completed. Order ID: " + OrderID);
    }

    // Test 8: Admin Payment Declining

    @Test(priority = 8, dependsOnMethods = "distributorBuyingGoldTest")
    public void adminCheckingPurchasedQuantityGoldAndDeclinePaymentTest() throws Exception {
        System.out.println("\n========== TEST 8: ADMIN PAYMENT DECLINE ==========");

        String Reason = eUtil.readDataFromExcel("Admin", 2, 1);

        requireOrderId();
        System.out.println("Order ID: " + OrderID);

        String adminUrl = pUtil.readDataFromPropertyFile("adminurl");
        String username = pUtil.readDataFromPropertyFile("adminusername");
        String password = pUtil.readDataFromPropertyFile("adminpassword");

        driver = createChromeDriver();

        driver.get(adminUrl);
        waitForPageLoad();

        new com.goldbharath.objectrepository.admin.LoginPage(driver).loginToAdmin(username, password);
        waitForPageLoad();

        new com.goldbharath.objectrepository.admin.DashboardPage(driver).clickOnManageOrdersLnk();
        Thread.sleep(2000);

        ManageOrdersPage moPage = new ManageOrdersPage(driver);

        moPage.checkingRecentlyBuyedCoinsDetailsDecline(driver, OrderID, Reason);
        Thread.sleep(2000);

        try {
            WebElement declined = new WebDriverWait(driver, Duration.ofSeconds(10))
                    .until(ExpectedConditions.visibilityOfElementLocated(By.xpath(
                            "//td[.='" + OrderID + "']/following-sibling::td/a[.='Payment Declined']")));
            if (declined.isDisplayed()) {
                System.out.println("Declined Msg Displayed");
            }
        } catch (Exception e) {
            System.out.println("Declined Msg Not Displayed");
        }
    }

    // Test 9: Distributor re-uploads payment details

    @Test(priority = 9, dependsOnMethods = "adminCheckingPurchasedQuantityGoldAndDeclinePaymentTest")
    public void distributorReUploadingPaymentDetailsTest() throws Exception {
        System.out.println("\n========== TEST 9: RE-UPLOAD PAYMENT DETAILS ==========");

        String transactionImage = System.getProperty("user.dir")
                + "/src/test/resources/assets/Customer_Transaction_History_Report_Example.png";
        String transactionIdNum = eUtil.readDataFromExcel("User", 1, 0);

        requireMobile();

        String userUrl = pUtil.readDataFromPropertyFile("userurl");
        String OTP = pUtil.readDataFromPropertyFile("userotp");

        driver = createChromeDriver();

        driver.get(userUrl);
        waitForPageLoad();

        new WelcomePage(driver).clickOnLoginLink();
        new LoginPage(driver).LoginToApplication(driver, registeredMobileNumber, OTP);
        waitForPageLoad();

        DashboardPage dbPage = new DashboardPage(driver);
        safeClick(dbPage.getUserProfileImg());
        Thread.sleep(2000);

        safeClick(dbPage.getCoinOrdersLnk());
        Thread.sleep(2000);

        wUtil.waitForPageLoad(driver);

        new GoldCoinsOrdersHistoryPage(driver)
                .clickOnReUploadPaymentDocumentBtnBasedOnOrderID(driver, OrderID);

        new UploadTransactionDetailsForGoldCoinsPage(driver)
                .ReUploadingTransactionDetails(driver, transactionImage, transactionIdNum);
        Thread.sleep(2000);
        System.out.println("Re Uploaded Transaction Image and Number");
    }

    // Test 10: Admin Payment Confirmation and Dispatch

    @Test(priority = 10, dependsOnMethods = "distributorReUploadingPaymentDetailsTest")
    public void adminCheckingPurchasedQuantityGoldAndConfirmPaymentTest() throws Exception {
        System.out.println("\n========== TEST 10: ADMIN PAYMENT CONFIRMATION ==========");

        String deliveryMsg = eUtil.readDataFromExcel("Admin", 2, 1);
        String daysToDeliver = wUtil.generateNextDaysDateAndTimeBasedOnIndex(3);

        requireOrderId();
        System.out.println("Order ID: " + OrderID);

        String adminUrl = pUtil.readDataFromPropertyFile("adminurl");
        String username = pUtil.readDataFromPropertyFile("adminusername");
        String password = pUtil.readDataFromPropertyFile("adminpassword");

        driver = createChromeDriver();

        driver.get(adminUrl);
        waitForPageLoad();

        new com.goldbharath.objectrepository.admin.LoginPage(driver).loginToAdmin(username, password);
        waitForPageLoad();

        new com.goldbharath.objectrepository.admin.DashboardPage(driver).clickOnManageOrdersLnk();
        Thread.sleep(2000);

        ManageOrdersPage moPage = new ManageOrdersPage(driver);

        moPage.checkingRecentlyBuyedCoinsDetailsAccepting(driver, OrderID);
        Thread.sleep(2000);

        System.out.println("========== DISPATCH PROCESS STARTED ==========");

        boolean verified = moPage.clickOnVerifyOrderBtnBasedOnOrderID(driver, OrderID);
        System.out.println("Verify Order button clicked: " + verified);

        Thread.sleep(2000);

        if (verified) {
            System.out.println("Opening dispatch confirmation form...");
            moPage.allActionsInConfirmDispatchPageInLLpPage(deliveryMsg, daysToDeliver);
            System.out.println("Dispatch confirmation form completed.");
            Thread.sleep(2000);
        } else {
            System.out.println("Verify Order button was not clicked.");
        }

        System.out.println("Checking final order status...");
        moPage.confirmingOrderStatus(driver, OrderID);

        System.out.println("========== DISPATCH PROCESS COMPLETED ==========");
    }

    // Test 11: Distributor Delivery Details Update

    @Test(priority = 11, dependsOnMethods = "adminCheckingPurchasedQuantityGoldAndConfirmPaymentTest")
    public void distributorUpdatingDeliveryDetailsTest() throws Exception {
        System.out.println("\n========== TEST 11: UPDATE DELIVERY DETAILS ==========");

        String idImage = System.getProperty("user.dir")
                + "/src/test/resources/assets/Aadhaar_Card.jpeg";
        String name = eUtil.readDataFromExcel("Admin", 6, 1);
        String phoneNumber = eUtil.readDataFromExcel("Admin", 7, 1);
        String idNumber = eUtil.readDataFromExcel("Admin", 8, 1);

        requireMobile();

        String userUrl = pUtil.readDataFromPropertyFile("userurl");
        String OTP = pUtil.readDataFromPropertyFile("userotp");

        driver = createChromeDriver();

        driver.get(userUrl);
        waitForPageLoad();

        new WelcomePage(driver).clickOnLoginLink();
        new LoginPage(driver).LoginToApplication(driver, registeredMobileNumber, OTP);
        waitForPageLoad();

        DashboardPage dbPage = new DashboardPage(driver);
        safeClick(dbPage.getUserProfileImg());
        Thread.sleep(2000);

        safeClick(dbPage.getCoinOrdersLnk());
        Thread.sleep(2000);

        wUtil.waitForPageLoad(driver);

        new GoldCoinsOrdersHistoryPage(driver)
                .clickOnUpdateDeliveryDetailsBtnBasedOnOrderID(driver, OrderID);
        Thread.sleep(2000);

        new UpdateDeliveryDetailsPage(driver)
                .updatingDeliveryDetails(driver, name, phoneNumber, idNumber, idImage);

        System.out.println("Delivery details updated successfully. Order ID: " + OrderID);
    }

    // Test 12: Admin Accepting Picker Details

    @Test(priority = 12, dependsOnMethods = "distributorUpdatingDeliveryDetailsTest")
    public void adminAcceptingPickerDetails() throws Exception {
        System.out.println("\n========== TEST 12: ADMIN ACCEPTING PICKER DETAILS ==========");

        requireOrderId();
        String orderIdFromMethod7 = OrderID;
        System.out.println("Order ID received from Test 7: " + orderIdFromMethod7);

        String adminUrl = pUtil.readDataFromPropertyFile("adminurl");
        String username = pUtil.readDataFromPropertyFile("adminusername");
        String password = pUtil.readDataFromPropertyFile("adminpassword");

        driver = createChromeDriver();

        driver.get(adminUrl);
        waitForPageLoad();

        new com.goldbharath.objectrepository.admin.LoginPage(driver).loginToAdmin(username, password);
        waitForPageLoad();

        new com.goldbharath.objectrepository.admin.DashboardPage(driver).clickOnManageOrdersLnk();
        waitForPageLoad();

        ManageOrdersPage moPage = new ManageOrdersPage(driver);

        moPage.clickOnCoinsLnk(driver);

        Thread.sleep(2000);
        moPage.clickOnPickerDetailsBtnBasedOnOrderIDAndAllActionsInThatPage(driver, orderIdFromMethod7);

        System.out.println("Picker Details action completed successfully. Order ID: " + orderIdFromMethod7);
    }

    // Shared checks

    private void requireMobile() throws Exception {
        if (registeredMobileNumber == null || registeredMobileNumber.trim().isEmpty()) {
            throw new Exception("Registered mobile number is not available.");
        }
    }

    private void requireOrderId() throws Exception {
        if (OrderID == null || OrderID.trim().isEmpty()) {
            throw new Exception("Order ID is not available from Test 7.");
        }
        OrderID = OrderID.trim();
    }

    // Closes the browser after every test attempt (pass, fail or retry).
    // TestNG calls the listener's onTestFailure/onTestSkipped BEFORE this method,
    // so the screenshot is taken while the browser is still open.
    @AfterMethod(alwaysRun = true)
    public void closeBrowser() {
        if (driver != null) {
            try {
                driver.quit();
            } catch (Exception e) {
                System.out.println("Browser close issue: " + e.getMessage());
            }
            driver = null;
        }
        DriverHolder.clear();
    }
}


























//package CheckingGold;
//
//import java.time.Duration;
//import java.util.ArrayList;
//import java.util.HashMap;
//import java.util.List;
//import java.util.Map;
//
//import org.openqa.selenium.By;
//import org.openqa.selenium.Dimension;
//import org.openqa.selenium.JavascriptExecutor;
//import org.openqa.selenium.Point;
//import org.openqa.selenium.WebDriver;
//import org.openqa.selenium.WebDriverException;
//import org.openqa.selenium.WebElement;
//import org.openqa.selenium.chrome.ChromeDriver;
//import org.openqa.selenium.chrome.ChromeOptions;
//import org.openqa.selenium.support.ui.ExpectedConditions;
//import org.openqa.selenium.support.ui.WebDriverWait;
//import org.testng.Assert;
//import org.testng.annotations.AfterMethod;
//import org.testng.annotations.DataProvider;
//import org.testng.annotations.Listeners;
//import org.testng.annotations.Test;
//
//import com.goldbharath.genericutilities.DriverHolder;
//import com.goldbharath.genericutilities.ExcelFileUtility;
//import com.goldbharath.genericutilities.ListenersImplementationClassWithoutBaseClass;
//import com.goldbharath.genericutilities.PropertyFileUtility;
//import com.goldbharath.genericutilities.WebDriverUtility;
//import com.goldbharath.objectrepository.admin.BusinessInformationPage;
//import com.goldbharath.objectrepository.admin.DistributorDetailsPage;
//import com.goldbharath.objectrepository.admin.LogoutPage;
//import com.goldbharath.objectrepository.admin.ManageDistributorPage;
//import com.goldbharath.objectrepository.admin.ManageOrdersPage;
//import com.goldbharath.objectrepository.user.BookGoldPage;
//import com.goldbharath.objectrepository.user.BuildYourGoldCoinCombinationPage;
//import com.goldbharath.objectrepository.user.DashboardPage;
//import com.goldbharath.objectrepository.user.GoldCoinsOrdersHistoryPage;
//import com.goldbharath.objectrepository.user.KycAsProprietorPage;
//import com.goldbharath.objectrepository.user.LoginPage;
//import com.goldbharath.objectrepository.user.RegisterPage;
//import com.goldbharath.objectrepository.user.ReviewYourGoldOrderPage;
//import com.goldbharath.objectrepository.user.UpdateDeliveryDetailsPage;
//import com.goldbharath.objectrepository.user.UploadTransactionDetailsForGoldCoinsPage;
//import com.goldbharath.objectrepository.user.UserProfilePage;
//import com.goldbharath.objectrepository.user.WelcomePage;
//import com.goldbharath.objectrepository.user.whatWouldYouLikeToBuyPage;
//
//import io.github.bonigarcia.wdm.WebDriverManager;
//
//@Listeners(ListenersImplementationClassWithoutBaseClass.class)
//public class One_RegisterAsProprietorBookingBuyingGoldCoinsFullWorkFlowTest {
//
//    WebDriverUtility wUtil = new WebDriverUtility();
//    PropertyFileUtility pUtil = new PropertyFileUtility();
//    ExcelFileUtility eUtil = new ExcelFileUtility();
//
//    private WebDriver driver;
//    private static String registeredMobileNumber;
//    private static String OrderID;
//
//    private static final String SHEET_NAME = "Sheet1";
//    private static final int WAIT_TIME = 30;
//
//    // ------------------------------------------------------------------
//    // Screen independence
//    //
//    // The website is responsive. On a small laptop screen (or with Windows
//    // display scaling of 125% / 150%) Chrome gives the page a much narrower
//    // viewport, so the layout changes: menus collapse, buttons move off-screen
//    // or get covered by sticky headers. The fix is to make every machine render
//    // the page at the SAME viewport, whatever the physical screen is.
//    //
//    // Override from the command line if needed:
//    //   -Dviewport.width=1920 -Dviewport.height=1080
//    //   -Dheadless=true          (best for CI / small laptops)
//    //   -Dviewport.fixed=false   (go back to a normal maximized window)
//    // ------------------------------------------------------------------
//    private static final int VIEW_W = Integer.getInteger("viewport.width", 1920);
//    private static final int VIEW_H = Integer.getInteger("viewport.height", 1080);
//    private static final boolean HEADLESS = Boolean.parseBoolean(System.getProperty("headless", "false"));
//    private static final boolean FIXED_VIEWPORT = Boolean.parseBoolean(System.getProperty("viewport.fixed", "true"));
//
//    private static boolean driverBinaryReady = false;
//
//    // Browser Utilities
//
//    private static synchronized void prepareDriverBinary() {
//        if (driverBinaryReady) {
//            return;
//        }
//        try {
//            WebDriverManager.chromedriver().setup();
//        } catch (Exception e) {
//            // Offline / corporate proxy: fall back to Selenium Manager or a chromedriver on PATH
//            System.out.println("WebDriverManager failed (" + e.getMessage() + "). Falling back to Selenium Manager.");
//        }
//        driverBinaryReady = true;
//    }
//
//    private WebDriver createChromeDriver() {
//        closeBrowser();   // never leave an old browser behind
//        prepareDriverBinary();
//
//        ChromeOptions options = new ChromeOptions();
//        options.addArguments(
//                "--disable-gpu",
//                "--window-position=0,0",
//                "--window-size=" + VIEW_W + "," + VIEW_H,
//                "--force-device-scale-factor=1",      // ignore Windows 125%/150% display scaling
//                "--disable-notifications", "--disable-popup-blocking", "--disable-infobars",
//                "--no-first-run", "--no-default-browser-check",
//                "--disable-search-engine-choice-screen");
//
//        options.addArguments(
//                "--disable-features=HttpsUpgrades,HttpsFirstBalancedModeAutoEnable,HttpsFirstModeV2ForEngagedSites",
//                "--unsafely-treat-insecure-origin-as-secure=http://stg.goldbharat.com");
//
//        if (HEADLESS) {
//            options.addArguments("--headless=new");
//        }
//
//        Map<String, Object> prefs = new HashMap<>();
//        prefs.put("https_first_mode_enabled", false);
//        prefs.put("credentials_enable_service", false);
//        prefs.put("profile.password_manager_enabled", false);
//        options.setExperimentalOption("prefs", prefs);
//
//        ChromeDriver webDriver = new ChromeDriver(options);
//
//        webDriver.manage().timeouts().implicitlyWait(Duration.ofSeconds(5));
//        webDriver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(90));
//        webDriver.manage().timeouts().scriptTimeout(Duration.ofSeconds(30));
//
//        applyFixedViewport(webDriver);
//
//        DriverHolder.set(webDriver);
//        return webDriver;
//    }
//
//    /**
//     * Gives the page the same viewport on every machine.
//     * maximize() is intentionally NOT used: it makes the viewport depend on the screen.
//     */
//    private void applyFixedViewport(ChromeDriver webDriver) {
//        if (!FIXED_VIEWPORT) {
//            webDriver.manage().window().maximize();
//            return;
//        }
//
//        try {
//            webDriver.manage().window().setPosition(new Point(0, 0));
//            webDriver.manage().window().setSize(new Dimension(VIEW_W, VIEW_H));
//        } catch (WebDriverException e) {
//            System.out.println("Could not resize window: " + e.getMessage());
//        }
//
//        // A window cannot be larger than the physical screen, so on a small laptop the
//        // line above is not enough. Emulate the full viewport through DevTools instead.
//        try {
//            Map<String, Object> metrics = new HashMap<>();
//            metrics.put("width", VIEW_W);
//            metrics.put("height", VIEW_H);
//            metrics.put("deviceScaleFactor", 1);
//            metrics.put("mobile", false);
//            webDriver.executeCdpCommand("Emulation.setDeviceMetricsOverride", metrics);
//        } catch (Exception e) {
//            System.out.println("Viewport emulation not applied: " + e.getMessage());
//        }
//
//        try {
//            Object size = webDriver.executeScript("return window.innerWidth + 'x' + window.innerHeight;");
//            System.out.println("Viewport in use: " + size + " (target " + VIEW_W + "x" + VIEW_H + ")");
//        } catch (Exception ignored) {
//            // informational only
//        }
//    }
//
//    private void waitForPageLoad() {
//        new WebDriverWait(driver, Duration.ofSeconds(WAIT_TIME))
//                .until(webDriver -> ((JavascriptExecutor) webDriver)
//                        .executeScript("return document.readyState").equals("complete"));
//    }
//
//    /**
//     * Scrolls the element into the middle of the screen and clicks it. If something still
//     * covers it (sticky header, toast, overlay) or it goes stale, falls back to a JS click.
//     */
//    private void safeClick(WebElement element) {
//        try {
//            ((JavascriptExecutor) driver).executeScript(
//                    "arguments[0].scrollIntoView({block:'center', inline:'center'});", element);
//            new WebDriverWait(driver, Duration.ofSeconds(WAIT_TIME))
//                    .until(ExpectedConditions.elementToBeClickable(element));
//            element.click();
//        } catch (WebDriverException e) {
//            System.out.println("Normal click failed (" + e.getClass().getSimpleName() + "), using JS click.");
//            ((JavascriptExecutor) driver).executeScript("arguments[0].click();", element);
//        }
//    }
//
//    private void clickRegisterButton() {
//        By registerButton = By.xpath("//button[normalize-space()='Register']");
//        WebElement button = new WebDriverWait(driver, Duration.ofSeconds(WAIT_TIME))
//                .until(ExpectedConditions.presenceOfElementLocated(registerButton));
//        safeClick(button);
//    }
//
//    // Test Data Provider
//
//    @DataProvider(name = "mobileNumbers")
//    public Object[][] mobileNumbers() throws Exception {
//        List<String> mobileNumbers = new ArrayList<>();
//
//        for (int row = 10; row <= 29; row++) {
//            String mobileNumber = eUtil.readDataFromExcel(SHEET_NAME, row, 1);
//
//            if (mobileNumber != null && !mobileNumber.trim().isEmpty()) {
//                mobileNumbers.add(mobileNumber.trim());
//                System.out.println("Excel Row " + row + " : " + mobileNumber.trim());
//            }
//        }
//
//        if (mobileNumbers.isEmpty()) {
//            throw new Exception("No mobile numbers found in Excel rows 10 to 29.");
//        }
//
//        return new Object[][] { { mobileNumbers } };
//    }
//
//    // Test 1: User Registration
//
//    @Test(priority = 1, dataProvider = "mobileNumbers")
//    public void RegisteringToGoldbharathTest(List<String> mobileNumbers) throws Exception {
//        System.out.println("\n========== TEST 1: USER REGISTRATION ==========");
//
//        String businessName = eUtil.readDataFromExcel(SHEET_NAME, 1, 1);
//        String personName = eUtil.readDataFromExcel(SHEET_NAME, 2, 1);
//        String email = eUtil.readDataFromExcel(SHEET_NAME, 3, 1);
//        String date = eUtil.readDataFromExcel(SHEET_NAME, 5, 1);
//        String pincode = eUtil.readDataFromExcel(SHEET_NAME, 6, 1);
//        String address = eUtil.readDataFromExcel(SHEET_NAME, 7, 1);
//        String userUrl = pUtil.readDataFromPropertyFile("userurl");
//
//        driver = createChromeDriver();
//
//        driver.get(userUrl);
//        waitForPageLoad();
//        clickRegisterButton();
//
//        RegisterPage registerPage = new RegisterPage(driver);
//
//        registeredMobileNumber = registerPage.registeringToGoldbharathApplication(
//                driver, businessName, personName, email, mobileNumbers, date, pincode, address);
//
//        Assert.assertNotNull(registeredMobileNumber, "Registered mobile number is NULL.");
//        Assert.assertFalse(registeredMobileNumber.trim().isEmpty(), "Registered mobile number is EMPTY.");
//
//        System.out.println("Registration successful. Mobile: " + registeredMobileNumber);
//        // browser is closed in closeBrowser() (@AfterMethod)
//    }
//
//    // Test 2: User Login and Proprietor KYC
//
//    @Test(priority = 2, dependsOnMethods = "RegisteringToGoldbharathTest")
//    public void loginUpdatingKycTest() throws Exception {
//        System.out.println("\n========== TEST 2: LOGIN AND PROPRIETOR KYC ==========");
//
//        requireMobile();
//
//        String proprietorName = eUtil.readDataFromExcel(SHEET_NAME, 34, 2);
//        String proprietorPan = eUtil.readDataFromExcel(SHEET_NAME, 35, 2);
//        String gstNumber = eUtil.readDataFromExcel(SHEET_NAME, 36, 2);
//        String bankName = eUtil.readDataFromExcel(SHEET_NAME, 37, 2);
//        String accountNumber = eUtil.readDataFromExcel(SHEET_NAME, 38, 2);
//        String ifscCode = eUtil.readDataFromExcel(SHEET_NAME, 39, 2);
//        String accountHolderName = eUtil.readDataFromExcel(SHEET_NAME, 40, 2);
//        String userUrl = pUtil.readDataFromPropertyFile("userurl");
//        String OTP = pUtil.readDataFromPropertyFile("userotp");
//
//        driver = createChromeDriver();
//
//        driver.get(userUrl);
//        waitForPageLoad();
//
//        new WelcomePage(driver).clickOnLoginLink();
//        new LoginPage(driver).LoginToApplication(driver, registeredMobileNumber, OTP);
//        waitForPageLoad();
//
//        new DashboardPage(driver).clickOnUserProfileImageAndLogoutLink(driver);
//        new UserProfilePage(driver).clickOnKycLink();
//
//        new KycAsProprietorPage(driver).proprietorKyc(driver, proprietorName, proprietorPan, gstNumber,
//                bankName, accountNumber, ifscCode, accountHolderName);
//
//        System.out.println("KYC completed successfully. Mobile: " + registeredMobileNumber);
//    }
//
//    // Test 3: Admin rejects distributor KYC
//
//    @Test(priority = 3, dependsOnMethods = "loginUpdatingKycTest")
//    public void loginToAdminRejectingDistributorKycTest() throws Exception {
//        System.out.println("\n========== TEST 3: ADMIN Rejecting DISTRIBUTOR Kyc FLOW ==========");
//
//        requireMobile();
//
//        String adminUrl = pUtil.readDataFromPropertyFile("adminurl");
//        String username = pUtil.readDataFromPropertyFile("adminusername");
//        String password = pUtil.readDataFromPropertyFile("adminpassword");
//        String ownerName = eUtil.readDataFromExcel(SHEET_NAME, 34, 2);
//        String goldLimit = eUtil.readDataFromExcel(SHEET_NAME, 48, 1);
//        String silverLimit = eUtil.readDataFromExcel(SHEET_NAME, 49, 1);
//
//        Assert.assertNotNull(goldLimit, "Gold limit is NULL in Excel.");
//        Assert.assertFalse(goldLimit.trim().isEmpty(), "Gold limit is EMPTY in Excel.");
//        Assert.assertNotNull(silverLimit, "Silver limit is NULL in Excel.");
//        Assert.assertFalse(silverLimit.trim().isEmpty(), "Silver limit is EMPTY in Excel.");
//
//        driver = createChromeDriver();
//
//        driver.get(adminUrl);
//        waitForPageLoad();
//
//        new com.goldbharath.objectrepository.admin.LoginPage(driver).loginToAdmin(username, password);
//        waitForPageLoad();
//
//        com.goldbharath.objectrepository.admin.DashboardPage adminDashboardPage =
//                new com.goldbharath.objectrepository.admin.DashboardPage(driver);
//
//        new WebDriverWait(driver, Duration.ofSeconds(WAIT_TIME))
//                .until(ExpectedConditions.elementToBeClickable(adminDashboardPage.getAllDistributorLnk())).click();
//
//        ManageDistributorPage manageDistributorPage = new ManageDistributorPage(driver);
//        manageDistributorPage.clickOnRecentlyRegisteredAndKycCompletedDistributor(
//                driver, registeredMobileNumber, ownerName);
//
//        new DistributorDetailsPage(driver).rejectingDistributorKycDetails();
//
//        Thread.sleep(2000);
//        manageDistributorPage.clickOnDistributorNameBasedOnMobileNumber(driver, registeredMobileNumber);
//
//        Thread.sleep(2000);
//        new DistributorDetailsPage(driver).checkingRejectedStatus(driver);
//
//        Thread.sleep(2000);
//    }
//
//    // Test 4: Distributor updates the rejected KYC
//
//    @Test(priority = 4, dependsOnMethods = "loginToAdminRejectingDistributorKycTest")
//    public void loginUpdatingRejectedKycTest() throws Exception {
//        System.out.println("\n========== TEST 4: Distributor LOGIN AND Updating Rejected PROPRIETOR KYC ==========");
//
//        requireMobile();
//
//        String proprietorName = eUtil.readDataFromExcel(SHEET_NAME, 34, 2);
//        String proprietorPan = eUtil.readDataFromExcel(SHEET_NAME, 35, 2);
//        String gstNumber = eUtil.readDataFromExcel(SHEET_NAME, 36, 2);
//        String bankName = eUtil.readDataFromExcel(SHEET_NAME, 37, 2);
//        String accountNumber = eUtil.readDataFromExcel(SHEET_NAME, 38, 2);
//        String ifscCode = eUtil.readDataFromExcel(SHEET_NAME, 39, 2);
//        String accountHolderName = eUtil.readDataFromExcel(SHEET_NAME, 40, 2);
//        String userUrl = pUtil.readDataFromPropertyFile("userurl");
//        String OTP = pUtil.readDataFromPropertyFile("userotp");
//
//        driver = createChromeDriver();
//
//        driver.get(userUrl);
//        waitForPageLoad();
//
//        new WelcomePage(driver).clickOnLoginLink();
//        new LoginPage(driver).LoginToApplication(driver, registeredMobileNumber, OTP);
//        waitForPageLoad();
//
//        new DashboardPage(driver).clickOnUserProfileImageAndLogoutLink(driver);
//        new UserProfilePage(driver).clickOnKycLink();
//
//        new KycAsProprietorPage(driver).proprietorKycAfterRejecting(driver, proprietorName, proprietorPan,
//                gstNumber, bankName, accountNumber, ifscCode, accountHolderName);
//
//        System.out.println("KYC completed successfully. Mobile: " + registeredMobileNumber);
//    }
//
//    // Test 5: Admin KYC approval and Gold/Silver limits
//
//    @Test(priority = 5, dependsOnMethods = "loginUpdatingRejectedKycTest")
//    public void loginToAdminApproveKycAndGivingGoldAndSilverLimitTest() throws Exception {
//        System.out.println("\n========== TEST 5: ADMIN accepting DISTRIBUTOR Kyc FLOW ==========");
//
//        requireMobile();
//
//        String adminUrl = pUtil.readDataFromPropertyFile("adminurl");
//        String username = pUtil.readDataFromPropertyFile("adminusername");
//        String password = pUtil.readDataFromPropertyFile("adminpassword");
//        String ownerName = eUtil.readDataFromExcel(SHEET_NAME, 34, 2);
//        String goldLimit = eUtil.readDataFromExcel(SHEET_NAME, 48, 1);
//        String silverLimit = eUtil.readDataFromExcel(SHEET_NAME, 49, 1);
//
//        Assert.assertNotNull(goldLimit, "Gold limit is NULL in Excel.");
//        Assert.assertFalse(goldLimit.trim().isEmpty(), "Gold limit is EMPTY in Excel.");
//        Assert.assertNotNull(silverLimit, "Silver limit is NULL in Excel.");
//        Assert.assertFalse(silverLimit.trim().isEmpty(), "Silver limit is EMPTY in Excel.");
//
//        driver = createChromeDriver();
//
//        driver.get(adminUrl);
//        waitForPageLoad();
//
//        new com.goldbharath.objectrepository.admin.LoginPage(driver).loginToAdmin(username, password);
//        waitForPageLoad();
//
//        com.goldbharath.objectrepository.admin.DashboardPage adminDashboardPage =
//                new com.goldbharath.objectrepository.admin.DashboardPage(driver);
//
//        new WebDriverWait(driver, Duration.ofSeconds(WAIT_TIME))
//                .until(ExpectedConditions.elementToBeClickable(adminDashboardPage.getAllDistributorLnk())).click();
//
//        ManageDistributorPage manageDistributorPage = new ManageDistributorPage(driver);
//        manageDistributorPage.clickOnRecentlyRegisteredAndKycCompletedDistributor(
//                driver, registeredMobileNumber, ownerName);
//
//        new DistributorDetailsPage(driver).acceptingDistributorKycDetails();
//
//        manageDistributorPage.clickOnRecentlyRegisteredDistributorEditButton(driver, registeredMobileNumber);
//
//        new BusinessInformationPage(driver).editingAndGivingSilverAndGoldLimit(silverLimit, goldLimit);
//
//        System.out.println("Admin flow completed successfully.");
//        System.out.println("Mobile: " + registeredMobileNumber);
//        System.out.println("Owner: " + ownerName);
//        System.out.println("Gold Limit: " + goldLimit);
//        System.out.println("Silver Limit: " + silverLimit);
//
//        Thread.sleep(2000);
//        new LogoutPage(driver).logoutOfApplication();
//    }
//
//    // Test 6: Distributor Gold Booking
//
//    @Test(priority = 6, dependsOnMethods = "loginToAdminApproveKycAndGivingGoldAndSilverLimitTest")
//    public void distributorBookingGoldTest() throws Exception {
//        System.out.println("\n========== TEST 6: DISTRIBUTOR GOLD BOOKING ==========");
//
//        requireMobile();
//
//        String userUrl = pUtil.readDataFromPropertyFile("userurl");
//        String OTP = pUtil.readDataFromPropertyFile("userotp");
//
//        driver = createChromeDriver();
//
//        driver.get(userUrl);
//        waitForPageLoad();
//
//        new WelcomePage(driver).clickOnLoginLink();
//        new LoginPage(driver).LoginToApplication(driver, registeredMobileNumber, OTP);
//        waitForPageLoad();
//
//        new DashboardPage(driver).clickOnBookGoldBtn(driver);
//        Thread.sleep(2000);
//
//        new BookGoldPage(driver).fetchingGoldLivePriceAndBookingGold(driver);
//
//        System.out.println("Gold booking completed. Mobile: " + registeredMobileNumber);
//    }
//
//    // Test 7: Distributor Gold Purchase and Payment Document Upload
//
//    @Test(priority = 7, dependsOnMethods = "distributorBookingGoldTest")
//    public void distributorBuyingGoldTest() throws Exception {
//        String serialNo = "1";
//        String transactionImage = System.getProperty("user.dir")
//                + "/src/test/resources/assets/Customer_Transaction_History_Report_Example.png";
//        String transactionIdNum = eUtil.readDataFromExcel("User", 1, 0);
//
//        System.out.println("\n========== TEST 7: DISTRIBUTOR GOLD BUYING ==========");
//
//        requireMobile();
//
//        String userUrl = pUtil.readDataFromPropertyFile("userurl");
//        String OTP = pUtil.readDataFromPropertyFile("userotp");
//
//        driver = createChromeDriver();
//
//        driver.get(userUrl);
//        waitForPageLoad();
//
//        new WelcomePage(driver).clickOnLoginLink();
//        new LoginPage(driver).LoginToApplication(driver, registeredMobileNumber, OTP);
//        waitForPageLoad();
//
//        Thread.sleep(2000);
//
//        new DashboardPage(driver).clickOnBuyGoldBtn(driver);
//        Thread.sleep(2000);
//
//        safeClick(new whatWouldYouLikeToBuyPage(driver).getGoldCoinsEle());
//        Thread.sleep(2000);
//
//        BuildYourGoldCoinCombinationPage bPage = new BuildYourGoldCoinCombinationPage(driver);
//        bPage.increaseGoldGramsAccToWeight(driver, "1", 1);
//        bPage.increaseGoldGramsAccToWeight(driver, "2", 2);
//        bPage.increaseGoldGramsAccToWeight(driver, "5", 1);
//        bPage.increaseGoldGramsAccToWeight(driver, "10", 2);
//        bPage.increaseGoldGramsAccToWeight(driver, "20", 1);
//        bPage.increaseGoldGramsAccToWeight(driver, "50", 1);
//        bPage.increaseGoldGramsAccToWeight(driver, "100", 1);
//
//        Thread.sleep(2000);
//        safeClick(bPage.getContinueBtn());
//        Thread.sleep(2000);
//
//        new ReviewYourGoldOrderPage(driver).takeAllDetailsAndClickProceedBtn(driver);
//        Thread.sleep(2000);
//
//        GoldCoinsOrdersHistoryPage gPage = new GoldCoinsOrdersHistoryPage(driver);
//        gPage.GetAllOrderDetailsBasedOnSerialNo(driver, serialNo);
//        Thread.sleep(2000);
//
//        OrderID = gPage.GetOrderIdBasedOnSerialNo(driver, serialNo);
//
//        if (OrderID == null || OrderID.trim().isEmpty()) {
//            throw new Exception("Order ID was not captured from Test 7.");
//        }
//
//        OrderID = OrderID.trim();
//        System.out.println("Test 7 Order ID generated: " + OrderID);
//
//        gPage.clickOnUpdatePaymentDocumentBtnBasedOnOrderID(driver, OrderID);
//        Thread.sleep(2000);
//
//        new UploadTransactionDetailsForGoldCoinsPage(driver)
//                .uploadingTransactionDetails(transactionImage, transactionIdNum);
//        Thread.sleep(2000);
//
//        gPage.successMsgValidation(driver, OrderID);
//
//        System.out.println("Gold purchase and payment document upload completed. Order ID: " + OrderID);
//    }
//
//    // Test 8: Admin Payment Declining
//
//    @Test(priority = 8, dependsOnMethods = "distributorBuyingGoldTest")
//    public void adminCheckingPurchasedQuantityGoldAndDeclinePaymentTest() throws Exception {
//        System.out.println("\n========== TEST 8: ADMIN PAYMENT DECLINE ==========");
//
//        String Reason = eUtil.readDataFromExcel("Admin", 2, 1);
//
//        requireOrderId();
//        System.out.println("Order ID: " + OrderID);
//
//        String adminUrl = pUtil.readDataFromPropertyFile("adminurl");
//        String username = pUtil.readDataFromPropertyFile("adminusername");
//        String password = pUtil.readDataFromPropertyFile("adminpassword");
//
//        driver = createChromeDriver();
//
//        driver.get(adminUrl);
//        waitForPageLoad();
//
//        new com.goldbharath.objectrepository.admin.LoginPage(driver).loginToAdmin(username, password);
//        waitForPageLoad();
//
//        new com.goldbharath.objectrepository.admin.DashboardPage(driver).clickOnManageOrdersLnk();
//        Thread.sleep(2000);
//
//        ManageOrdersPage moPage = new ManageOrdersPage(driver);
//
//        moPage.checkingRecentlyBuyedCoinsDetailsDecline(driver, OrderID, Reason);
//        Thread.sleep(2000);
//
//        try {
//            WebElement declined = new WebDriverWait(driver, Duration.ofSeconds(10))
//                    .until(ExpectedConditions.visibilityOfElementLocated(By.xpath(
//                            "//td[.='" + OrderID + "']/following-sibling::td/a[.='Payment Declined']")));
//            if (declined.isDisplayed()) {
//                System.out.println("Declined Msg Displayed");
//            }
//        } catch (Exception e) {
//            System.out.println("Declined Msg Not Displayed");
//        }
//    }
//
//    // Test 9: Distributor re-uploads payment details
//
//    @Test(priority = 9, dependsOnMethods = "adminCheckingPurchasedQuantityGoldAndDeclinePaymentTest")
//    public void distributorReUploadingPaymentDetailsTest() throws Exception {
//        System.out.println("\n========== TEST 9: RE-UPLOAD PAYMENT DETAILS ==========");
//
//        String transactionImage = System.getProperty("user.dir")
//                + "/src/test/resources/assets/Customer_Transaction_History_Report_Example.png";
//        String transactionIdNum = eUtil.readDataFromExcel("User", 1, 0);
//
//        requireMobile();
//
//        String userUrl = pUtil.readDataFromPropertyFile("userurl");
//        String OTP = pUtil.readDataFromPropertyFile("userotp");
//
//        driver = createChromeDriver();
//
//        driver.get(userUrl);
//        waitForPageLoad();
//
//        new WelcomePage(driver).clickOnLoginLink();
//        new LoginPage(driver).LoginToApplication(driver, registeredMobileNumber, OTP);
//        waitForPageLoad();
//
//        DashboardPage dbPage = new DashboardPage(driver);
//        safeClick(dbPage.getUserProfileImg());
//        Thread.sleep(2000);
//
//        safeClick(dbPage.getCoinOrdersLnk());
//        Thread.sleep(2000);
//
//        wUtil.waitForPageLoad(driver);
//
//        new GoldCoinsOrdersHistoryPage(driver)
//                .clickOnReUploadPaymentDocumentBtnBasedOnOrderID(driver, OrderID);
//
//        new UploadTransactionDetailsForGoldCoinsPage(driver)
//                .ReUploadingTransactionDetails(driver, transactionImage, transactionIdNum);
//        Thread.sleep(2000);
//        System.out.println("Re Uploaded Transaction Image and Number");
//    }
//
//    // Test 10: Admin Payment Confirmation and Dispatch
//
//    @Test(priority = 10, dependsOnMethods = "distributorReUploadingPaymentDetailsTest")
//    public void adminCheckingPurchasedQuantityGoldAndConfirmPaymentTest() throws Exception {
//        System.out.println("\n========== TEST 10: ADMIN PAYMENT CONFIRMATION ==========");
//
//        String deliveryMsg = eUtil.readDataFromExcel("Admin", 2, 1);
//        String daysToDeliver = wUtil.generateNextDaysDateAndTimeBasedOnIndex(3);
//
//        requireOrderId();
//        System.out.println("Order ID: " + OrderID);
//
//        String adminUrl = pUtil.readDataFromPropertyFile("adminurl");
//        String username = pUtil.readDataFromPropertyFile("adminusername");
//        String password = pUtil.readDataFromPropertyFile("adminpassword");
//
//        driver = createChromeDriver();
//
//        driver.get(adminUrl);
//        waitForPageLoad();
//
//        new com.goldbharath.objectrepository.admin.LoginPage(driver).loginToAdmin(username, password);
//        waitForPageLoad();
//
//        new com.goldbharath.objectrepository.admin.DashboardPage(driver).clickOnManageOrdersLnk();
//        Thread.sleep(2000);
//
//        ManageOrdersPage moPage = new ManageOrdersPage(driver);
//
//        moPage.checkingRecentlyBuyedCoinsDetailsAccepting(driver, OrderID);
//        Thread.sleep(2000);
//
//        System.out.println("========== DISPATCH PROCESS STARTED ==========");
//
//        boolean verified = moPage.clickOnVerifyOrderBtnBasedOnOrderID(driver, OrderID);
//        System.out.println("Verify Order button clicked: " + verified);
//
//        Thread.sleep(2000);
//
//        if (verified) {
//            System.out.println("Opening dispatch confirmation form...");
//            moPage.allActionsInConfirmDispatchPageInLLpPage(deliveryMsg, daysToDeliver);
//            System.out.println("Dispatch confirmation form completed.");
//            Thread.sleep(2000);
//        } else {
//            System.out.println("Verify Order button was not clicked.");
//        }
//
//        System.out.println("Checking final order status...");
//        moPage.confirmingOrderStatus(driver, OrderID);
//
//        System.out.println("========== DISPATCH PROCESS COMPLETED ==========");
//    }
//
//    // Test 11: Distributor Delivery Details Update
//
//    @Test(priority = 11, dependsOnMethods = "adminCheckingPurchasedQuantityGoldAndConfirmPaymentTest")
//    public void distributorUpdatingDeliveryDetailsTest() throws Exception {
//        System.out.println("\n========== TEST 11: UPDATE DELIVERY DETAILS ==========");
//
//        String idImage = System.getProperty("user.dir")
//                + "/src/test/resources/assets/Aadhaar_Card.jpeg";
//        String name = eUtil.readDataFromExcel("Admin", 6, 1);
//        String phoneNumber = eUtil.readDataFromExcel("Admin", 7, 1);
//        String idNumber = eUtil.readDataFromExcel("Admin", 8, 1);
//
//        requireMobile();
//
//        String userUrl = pUtil.readDataFromPropertyFile("userurl");
//        String OTP = pUtil.readDataFromPropertyFile("userotp");
//
//        driver = createChromeDriver();
//
//        driver.get(userUrl);
//        waitForPageLoad();
//
//        new WelcomePage(driver).clickOnLoginLink();
//        new LoginPage(driver).LoginToApplication(driver, registeredMobileNumber, OTP);
//        waitForPageLoad();
//
//        DashboardPage dbPage = new DashboardPage(driver);
//        safeClick(dbPage.getUserProfileImg());
//        Thread.sleep(2000);
//
//        safeClick(dbPage.getCoinOrdersLnk());
//        Thread.sleep(2000);
//
//        wUtil.waitForPageLoad(driver);
//
//        new GoldCoinsOrdersHistoryPage(driver)
//                .clickOnUpdateDeliveryDetailsBtnBasedOnOrderID(driver, OrderID);
//        Thread.sleep(2000);
//
//        new UpdateDeliveryDetailsPage(driver)
//                .updatingDeliveryDetails(driver, name, phoneNumber, idNumber, idImage);
//
//        System.out.println("Delivery details updated successfully. Order ID: " + OrderID);
//    }
//
//    // Test 12: Admin Accepting Picker Details
//
//    @Test(priority = 12, dependsOnMethods = "distributorUpdatingDeliveryDetailsTest")
//    public void adminAcceptingPickerDetails() throws Exception {
//        System.out.println("\n========== TEST 12: ADMIN ACCEPTING PICKER DETAILS ==========");
//
//        requireOrderId();
//        String orderIdFromMethod7 = OrderID;
//        System.out.println("Order ID received from Test 7: " + orderIdFromMethod7);
//
//        String adminUrl = pUtil.readDataFromPropertyFile("adminurl");
//        String username = pUtil.readDataFromPropertyFile("adminusername");
//        String password = pUtil.readDataFromPropertyFile("adminpassword");
//
//        driver = createChromeDriver();
//
//        driver.get(adminUrl);
//        waitForPageLoad();
//
//        new com.goldbharath.objectrepository.admin.LoginPage(driver).loginToAdmin(username, password);
//        waitForPageLoad();
//
//        new com.goldbharath.objectrepository.admin.DashboardPage(driver).clickOnManageOrdersLnk();
//        waitForPageLoad();
//
//        ManageOrdersPage moPage = new ManageOrdersPage(driver);
//
//        moPage.clickOnCoinsLnk(driver);
//
//        Thread.sleep(2000);
//        moPage.clickOnPickerDetailsBtnBasedOnOrderIDAndAllActionsInThatPage(driver, orderIdFromMethod7);
//
//        System.out.println("Picker Details action completed successfully. Order ID: " + orderIdFromMethod7);
//    }
//
//    // Shared checks
//
//    private void requireMobile() throws Exception {
//        if (registeredMobileNumber == null || registeredMobileNumber.trim().isEmpty()) {
//            throw new Exception("Registered mobile number is not available.");
//        }
//    }
//
//    private void requireOrderId() throws Exception {
//        if (OrderID == null || OrderID.trim().isEmpty()) {
//            throw new Exception("Order ID is not available from Test 7.");
//        }
//        OrderID = OrderID.trim();
//    }
//
//    // Closes the browser after every test attempt (pass, fail or retry).
//    // TestNG calls the listener's onTestFailure/onTestSkipped BEFORE this method,
//    // so the screenshot is taken while the browser is still open.
//    @AfterMethod(alwaysRun = true)
//    public void closeBrowser() {
//        if (driver != null) {
//            try {
//                driver.quit();
//            } catch (Exception e) {
//                System.out.println("Browser close issue: " + e.getMessage());
//            }
//            driver = null;
//        }
//        DriverHolder.clear();
//    }
//}
