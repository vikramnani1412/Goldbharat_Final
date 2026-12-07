package CheckingGold;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.Point;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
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
import com.goldbharath.objectrepository.user.KycAsLLpPage;
import com.goldbharath.objectrepository.user.KycAsLtdPage;
import com.goldbharath.objectrepository.user.KycAsProprietorPage;
import com.goldbharath.objectrepository.user.KycAsPvtLtdPage;
import com.goldbharath.objectrepository.user.LoginPage;
import com.goldbharath.objectrepository.user.RegisterPage;
import com.goldbharath.objectrepository.user.ReviewYourGoldOrderPage;
import com.goldbharath.objectrepository.user.UpdateDeliveryDetailsPage;
import com.goldbharath.objectrepository.user.UploadTransactionDetailsForGoldCoinsPage;
import com.goldbharath.objectrepository.user.UserProfilePage;
import com.goldbharath.objectrepository.user.WelcomePage;
import com.goldbharath.objectrepository.user.whatWouldYouLikeToBuyPage;

import io.github.bonigarcia.wdm.WebDriverManager;

/**
 * Runs the full 12 step distributor workflow for ALL business types in one go, driven by a DataProvider.
 *
 * Order: Proprietor, Pvt Ltd, LLP, Ltd. Each type runs start to finish (registration to picker details)
 * before the next one starts. If a type fails, it is reported as failed and the next type still runs.
 *
 * To run only some types:  -DbusinessTypes=LLP,LTD     (default: PROPRIETOR,PVT_LTD,LLP,LTD)
 * Extra retries per step (steps 2 to 12):  -Dstep.retries=1   (default 1, use 0 to disable)
 *
 * Do not run this in parallel: all types share one Excel file and one mobile number pool.
 */
@Listeners(ListenersImplementationClassWithoutBaseClass.class)
public class AllBusinessTypesWorkFlowsUsingOneDataProvider {

    // ------------------------------------------------------------------
    // Business type: the only thing that differs between the four old classes
    // ------------------------------------------------------------------
    public enum BusinessType {
        PROPRIETOR("Proprietor", 2),
        LLP("LLP", 5),
        LTD("Ltd", 8),
        PVT_LTD("Pvt Ltd", 11);

        final String label;
        final int excelColumn;   // column in Sheet1 that holds this type's KYC data (rows 34 onwards)

        BusinessType(String label, int excelColumn) {
            this.label = label;
            this.excelColumn = excelColumn;
        }

        static BusinessType from(String text) {
            String wanted = normalize(text);
            for (BusinessType t : values()) {
                if (normalize(t.name()).equals(wanted)) {
                    return t;
                }
            }
            throw new IllegalArgumentException("Unknown businessType '" + text
                    + "'. Use one of: PROPRIETOR, LLP, LTD, PVT_LTD");
        }

        private static String normalize(String s) {
            return s == null ? "" : s.replaceAll("[^A-Za-z]", "").toUpperCase();
        }
    }

    private BusinessType type = BusinessType.PROPRIETOR;

    WebDriverUtility wUtil = new WebDriverUtility();
    PropertyFileUtility pUtil = new PropertyFileUtility();
    ExcelFileUtility eUtil = new ExcelFileUtility();

    private WebDriver driver;
    // Instance fields: each <test> block gets its own instance, so business types never share state.
    private String registeredMobileNumber;
    private String OrderID;

    private static final String SHEET_NAME = "Sheet1";
    private static final int WAIT_TIME = 30;

    // ------------------------------------------------------------------
    // Screen independence (see viewport notes: same page size on every machine)
    //   -Dviewport.width=1920 -Dviewport.height=1080 -Dheadless=true -Dviewport.fixed=false
    // ------------------------------------------------------------------
    private static final int VIEW_W = Integer.getInteger("viewport.width", 1920);
    private static final int VIEW_H = Integer.getInteger("viewport.height", 1080);
    private static final boolean HEADLESS = Boolean.parseBoolean(System.getProperty("headless", "false"));
    private static final boolean FIXED_VIEWPORT = Boolean.parseBoolean(System.getProperty("viewport.fixed", "true"));

    private static boolean driverBinaryReady = false;

    // Browser Utilities

    private static synchronized void prepareDriverBinary() {
        if (driverBinaryReady) {
            return;
        }
        try {
            WebDriverManager.chromedriver().setup();
        } catch (Exception e) {
            System.out.println("WebDriverManager failed (" + e.getMessage() + "). Falling back to Selenium Manager.");
        }
        driverBinaryReady = true;
    }

    private WebDriver createChromeDriver() {
        closeBrowser();   // never leave an old browser behind
        prepareDriverBinary();

        ChromeOptions options = new ChromeOptions();
        options.addArguments(
                "--disable-gpu",
                "--window-position=0,0",
                "--window-size=" + VIEW_W + "," + VIEW_H,
                "--force-device-scale-factor=1",
                "--disable-notifications", "--disable-popup-blocking", "--disable-infobars",
                "--no-first-run", "--no-default-browser-check",
                "--disable-search-engine-choice-screen");

        options.addArguments(
                "--disable-features=HttpsUpgrades,HttpsFirstBalancedModeAutoEnable,HttpsFirstModeV2ForEngagedSites",
                "--unsafely-treat-insecure-origin-as-secure=http://stg.goldbharat.com");

        if (HEADLESS) {
            options.addArguments("--headless=new");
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

        applyFixedViewport(webDriver);
        logDisplayInfo(webDriver);

        DriverHolder.set(webDriver);
        return webDriver;
    }

    private void applyFixedViewport(ChromeDriver webDriver) {
        if (!FIXED_VIEWPORT) {
            webDriver.manage().window().maximize();
            return;
        }

        try {
            webDriver.manage().window().setPosition(new Point(0, 0));
            webDriver.manage().window().setSize(new Dimension(VIEW_W, VIEW_H));
        } catch (WebDriverException e) {
            System.out.println("Could not resize window: " + e.getMessage());
        }

        try {
            Map<String, Object> metrics = new HashMap<>();
            metrics.put("width", VIEW_W);
            metrics.put("height", VIEW_H);
            metrics.put("deviceScaleFactor", 1);
            metrics.put("mobile", false);
            webDriver.executeCdpCommand("Emulation.setDeviceMetricsOverride", metrics);
        } catch (Exception e) {
            System.out.println("Viewport emulation not applied: " + e.getMessage());
        }
    }

    private void waitForPageLoad() {
        new WebDriverWait(driver, Duration.ofSeconds(WAIT_TIME))
                .until(webDriver -> ((JavascriptExecutor) webDriver)
                        .executeScript("return document.readyState").equals("complete"));
    }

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

    /** Same as safeClick(WebElement) but finds the element itself and retries once if the page re-renders. */
    private void safeClick(By locator) {
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                WebElement element = new WebDriverWait(driver, Duration.ofSeconds(WAIT_TIME))
                        .until(ExpectedConditions.presenceOfElementLocated(locator));
                safeClick(element);
                return;
            } catch (StaleElementReferenceException e) {
                if (attempt == 2) {
                    throw e;
                }
            }
        }
    }

    /** Prints what the browser actually got, so a failure on another machine can be diagnosed from the log. */
    private void logDisplayInfo(ChromeDriver webDriver) {
        try {
            Object info = webDriver.executeScript(
                    "return window.innerWidth + 'x' + window.innerHeight + ' @ pixel ratio ' + window.devicePixelRatio;");
            System.out.println("Viewport in use: " + info + " (target " + VIEW_W + "x" + VIEW_H + ")");
        } catch (Exception ignored) {
            // informational only
        }
        if (!HEADLESS && !java.awt.GraphicsEnvironment.isHeadless()) {
            try {
                java.awt.Dimension screen = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
                System.out.println("Physical screen: " + screen.width + "x" + screen.height);
                if (screen.width < VIEW_W || screen.height < VIEW_H) {
                    System.out.println("Small screen detected: the page is rendered at " + VIEW_W + "x" + VIEW_H
                            + " by emulation, but only part of it is visible. For the steadiest runs use -Dheadless=true");
                }
            } catch (Exception ignored) {
                // informational only
            }
        }
    }

    private void clickRegisterButton() {
        By registerButton = By.xpath("//button[normalize-space()='Register']");
        WebElement button = new WebDriverWait(driver, Duration.ofSeconds(WAIT_TIME))
                .until(ExpectedConditions.presenceOfElementLocated(registerButton));
        safeClick(button);
    }

    // ------------------------------------------------------------------
    // Everything that depends on the business type lives in these two helpers
    // ------------------------------------------------------------------

    private String kycCell(int row) throws Exception {
        return eUtil.readDataFromExcel(SHEET_NAME, row, type.excelColumn);
    }

    /** Fills the KYC form for the current business type (first time, or again after admin rejection). */
    private void submitKyc(boolean afterRejection) throws Exception {
        switch (type) {

        case PROPRIETOR: {
            String proprietorName = kycCell(34);
            String proprietorPan = kycCell(35);
            String gstNumber = kycCell(36);
            String bankName = kycCell(37);
            String accountNumber = kycCell(38);
            String ifscCode = kycCell(39);
            String accountHolderName = kycCell(40);

            KycAsProprietorPage page = new KycAsProprietorPage(driver);
            if (afterRejection) {
                page.proprietorKycAfterRejecting(driver, proprietorName, proprietorPan, gstNumber,
                        bankName, accountNumber, ifscCode, accountHolderName);
            } else {
                page.proprietorKyc(driver, proprietorName, proprietorPan, gstNumber,
                        bankName, accountNumber, ifscCode, accountHolderName);
            }
            break;
        }

        case LLP: {
            String directorName = kycCell(34);
            String directorMobileNumber = kycCell(35);
            String directorAadharNumber = kycCell(36);
            String companyPanNumber = kycCell(37);
            String companyGstNumber = kycCell(38);
            String directorCinNumber = kycCell(39);
            String bankName = kycCell(40);
            String accountNumber = kycCell(41);
            String ifscCode = kycCell(42);
            String accountHolderName = kycCell(43);

            KycAsLLpPage page = new KycAsLLpPage(driver);
            if (afterRejection) {
                page.LLpKycAfterRejected(driver, directorName, directorMobileNumber, directorAadharNumber,
                        companyPanNumber, companyGstNumber, directorCinNumber, bankName, accountNumber,
                        ifscCode, accountHolderName);
            } else {
                page.LLpKyc(driver, directorName, directorMobileNumber, directorAadharNumber,
                        companyPanNumber, companyGstNumber, directorCinNumber, bankName, accountNumber,
                        ifscCode, accountHolderName);
            }
            break;
        }

        case LTD: {
            String name = kycCell(34);
            String mobileNumber = kycCell(35);
            String aadharNumber = kycCell(36);
            String panNumber = kycCell(37);
            String secondDirectorName = kycCell(38);
            String gstNumber = kycCell(39);
            String cinNumber = kycCell(40);
            String bankName = kycCell(41);
            String acNumber = kycCell(42);
            String ifscCode = kycCell(43);
            String accountHolderName = kycCell(44);

            KycAsLtdPage page = new KycAsLtdPage(driver);
            if (afterRejection) {
                page.LtdKycAfterRejected(driver, name, mobileNumber, aadharNumber, panNumber,
                        secondDirectorName, gstNumber, cinNumber, bankName, acNumber, ifscCode, accountHolderName);
            } else {
                page.LtdKyc(driver, name, mobileNumber, aadharNumber, panNumber,
                        secondDirectorName, gstNumber, cinNumber, bankName, acNumber, ifscCode, accountHolderName);
            }
            break;
        }

        case PVT_LTD: {
            String name = kycCell(34);
            String mobileNumber = kycCell(35);
            String aadharNumber = kycCell(36);
            String panNumber = kycCell(37);
            String secondDirectorName = kycCell(38);
            String gstNumber = kycCell(39);
            String cinNumber = kycCell(40);
            String bankName = kycCell(41);
            String acNumber = kycCell(42);
            String ifscCode = kycCell(43);
            String accountHolderName = kycCell(44);

            KycAsPvtLtdPage page = new KycAsPvtLtdPage(driver);
            if (afterRejection) {
                page.PvtLtdKycAfterRejected(driver, name, mobileNumber, aadharNumber, panNumber,
                        secondDirectorName, gstNumber, cinNumber, bankName, acNumber, ifscCode, accountHolderName);
            } else {
                page.PvtLtdKyc(driver, name, mobileNumber, aadharNumber, panNumber,
                        secondDirectorName, gstNumber, cinNumber, bankName, acNumber, ifscCode, accountHolderName);
            }
            break;
        }

        default:
            throw new IllegalStateException("Unhandled business type: " + type);
        }
    }

    /** Admin side: each business type has its own limit-editing method on BusinessInformationPage. */
    private void giveGoldAndSilverLimit(BusinessInformationPage page, String silverLimit, String goldLimit)
            throws Exception {
        switch (type) {
        case PROPRIETOR:
            page.editingAndGivingSilverAndGoldLimit(silverLimit, goldLimit);
            break;
        case LLP:
            page.editingAndGivingSilverAndGoldLimitForLLP(silverLimit, goldLimit);
            break;
        case LTD:
        case PVT_LTD:
            page.editingAndGivingSilverAndGoldLimitForLtd(silverLimit, goldLimit);
            break;
        default:
            throw new IllegalStateException("Unhandled business type: " + type);
        }
    }

    // Mobile number pool (rows 10 to 29 of Sheet1)

    private List<String> loadMobileNumbers() throws Exception {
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

        return mobileNumbers;
    }

    // ------------------------------------------------------------------
    // The only @Test: one invocation per business type, supplied by the DataProvider
    // ------------------------------------------------------------------

    private static final int STEP_RETRIES = Math.max(0, Integer.getInteger("step.retries", 1));

    @DataProvider(name = "businessTypes")
    public Object[][] businessTypes() {
        String requested = System.getProperty("businessTypes", "PROPRIETOR,PVT_LTD,LLP,LTD");
        List<Object[]> rows = new ArrayList<>();
        for (String name : requested.split(",")) {
            if (!name.trim().isEmpty()) {
                rows.add(new Object[] { BusinessType.from(name) });
            }
        }
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("No business types selected in -DbusinessTypes");
        }
        return rows.toArray(new Object[0][]);
    }

    @Test(dataProvider = "businessTypes")
    public void completeDistributorWorkflowTest(BusinessType businessType) throws Exception {
        this.type = businessType;
        this.registeredMobileNumber = null;   // every business type starts clean
        this.OrderID = null;

        System.out.println("\n################ BUSINESS TYPE: " + type.label + " ################");

        runStep(1, "Registration", false, this::RegisteringToGoldbharathTest);
        runStep(2, "Login and KYC", true, this::loginUpdatingKycTest);
        runStep(3, "Admin rejects KYC", true, this::loginToAdminRejectingDistributorKycTest);
        runStep(4, "Distributor updates rejected KYC", true, this::loginUpdatingRejectedKycTest);
        runStep(5, "Admin approves KYC and sets limits", true, this::loginToAdminApproveKycAndGivingGoldAndSilverLimitTest);
        runStep(6, "Gold booking", true, this::distributorBookingGoldTest);
        runStep(7, "Gold buying and payment upload", true, this::distributorBuyingGoldTest);
        runStep(8, "Admin declines payment", true, this::adminCheckingPurchasedQuantityGoldAndDeclinePaymentTest);
        runStep(9, "Distributor re-uploads payment", true, this::distributorReUploadingPaymentDetailsTest);
        runStep(10, "Admin confirms payment and dispatches", true, this::adminCheckingPurchasedQuantityGoldAndConfirmPaymentTest);
        runStep(11, "Distributor updates delivery details", true, this::distributorUpdatingDeliveryDetailsTest);
        runStep(12, "Admin accepts picker details", true, this::adminAcceptingPickerDetails);

        System.out.println("################ " + type.label + ": ALL 12 STEPS PASSED ################");
    }

    @FunctionalInterface
    private interface Step {
        void run() throws Exception;
    }

    /**
     * Runs one step. A failed step is retried (like the old RetryAnalyzer) with a fresh browser.
     * When retries are used up the failure is rethrown, so this business type stops and is reported
     * as failed, and TestNG moves on to the next business type. The browser of the failed attempt is
     * left open until the listener has taken its screenshot (closeBrowser runs after it).
     */
    private void runStep(int number, String name, boolean retryable, Step step) throws Exception {
        int attempts = retryable ? 1 + STEP_RETRIES : 1;
        Throwable last = null;

        for (int attempt = 1; attempt <= attempts; attempt++) {
            System.out.println(">>> [" + type.label + "] STEP " + number + "/12: " + name
                    + (attempt > 1 ? "  (retry " + (attempt - 1) + ")" : ""));
            try {
                step.run();
                return;
            } catch (Exception | AssertionError e) {
                last = e;
                System.out.println("!!! [" + type.label + "] STEP " + number + " failed: " + e);
            }
        }
        throw new AssertionError("[" + type.label + "] Step " + number + " (" + name + ") failed: " + last, last);
    }

    // Test 1: User Registration

    private void RegisteringToGoldbharathTest() throws Exception {
        List<String> mobileNumbers = loadMobileNumbers();
        System.out.println("\n========== TEST 1 [" + type.label + "]: USER REGISTRATION ==========");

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
    }

    // Test 2: User Login and KYC (type specific)

    private void loginUpdatingKycTest() throws Exception {
        System.out.println("\n========== TEST 2 [" + type.label + "]: LOGIN AND KYC ==========");

        requireMobile();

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

        submitKyc(false);

        System.out.println("KYC completed successfully. Mobile: " + registeredMobileNumber);
    }

    // Test 3: Admin rejects distributor KYC

    private void loginToAdminRejectingDistributorKycTest() throws Exception {
        System.out.println("\n========== TEST 3 [" + type.label + "]: ADMIN REJECTING DISTRIBUTOR KYC ==========");

        requireMobile();

        String adminUrl = pUtil.readDataFromPropertyFile("adminurl");
        String username = pUtil.readDataFromPropertyFile("adminusername");
        String password = pUtil.readDataFromPropertyFile("adminpassword");
        // NOTE: all four original classes read the owner name from column 2 (the Proprietor column). Kept as is.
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

        safeClick(adminDashboardPage.getAllDistributorLnk());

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

    // Test 4: Distributor updates the rejected KYC (type specific)

    private void loginUpdatingRejectedKycTest() throws Exception {
        System.out.println("\n========== TEST 4 [" + type.label + "]: DISTRIBUTOR UPDATING REJECTED KYC ==========");

        requireMobile();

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

        submitKyc(true);

        System.out.println("KYC completed successfully. Mobile: " + registeredMobileNumber);
    }

    // Test 5: Admin KYC approval and Gold/Silver limits (type specific limit method)

    private void loginToAdminApproveKycAndGivingGoldAndSilverLimitTest() throws Exception {
        System.out.println("\n========== TEST 5 [" + type.label + "]: ADMIN ACCEPTING DISTRIBUTOR KYC ==========");

        requireMobile();

        String adminUrl = pUtil.readDataFromPropertyFile("adminurl");
        String username = pUtil.readDataFromPropertyFile("adminusername");
        String password = pUtil.readDataFromPropertyFile("adminpassword");
        String ownerName = eUtil.readDataFromExcel(SHEET_NAME, 34, 2);   // same as the original classes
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

        safeClick(adminDashboardPage.getAllDistributorLnk());

        ManageDistributorPage manageDistributorPage = new ManageDistributorPage(driver);
        manageDistributorPage.clickOnRecentlyRegisteredAndKycCompletedDistributor(
                driver, registeredMobileNumber, ownerName);

        new DistributorDetailsPage(driver).acceptingDistributorKycDetails();

        manageDistributorPage.clickOnRecentlyRegisteredDistributorEditButton(driver, registeredMobileNumber);

        giveGoldAndSilverLimit(new BusinessInformationPage(driver), silverLimit, goldLimit);

        System.out.println("Admin flow completed successfully.");
        System.out.println("Business type: " + type.label);
        System.out.println("Mobile: " + registeredMobileNumber);
        System.out.println("Gold Limit: " + goldLimit);
        System.out.println("Silver Limit: " + silverLimit);

        Thread.sleep(2000);
        new LogoutPage(driver).logoutOfApplication();
    }

    // Test 6: Distributor Gold Booking

    private void distributorBookingGoldTest() throws Exception {
        System.out.println("\n========== TEST 6 [" + type.label + "]: DISTRIBUTOR GOLD BOOKING ==========");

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

    private void distributorBuyingGoldTest() throws Exception {
        String serialNo = "1";
        String transactionImage = System.getProperty("user.dir")
                + "/src/test/resources/assets/Customer_Transaction_History_Report_Example.png";
        String transactionIdNum = eUtil.readDataFromExcel("User", 1, 0);

        System.out.println("\n========== TEST 7 [" + type.label + "]: DISTRIBUTOR GOLD BUYING ==========");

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

    private void adminCheckingPurchasedQuantityGoldAndDeclinePaymentTest() throws Exception {
        System.out.println("\n========== TEST 8 [" + type.label + "]: ADMIN PAYMENT DECLINE ==========");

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

    private void distributorReUploadingPaymentDetailsTest() throws Exception {
        System.out.println("\n========== TEST 9 [" + type.label + "]: RE-UPLOAD PAYMENT DETAILS ==========");

        String transactionImage = System.getProperty("user.dir")
                + "/src/test/resources/assets/Customer_Transaction_History_Report_Example.png";
        String transactionIdNum = eUtil.readDataFromExcel("User", 1, 0);

        requireMobile();
        requireOrderId();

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

    private void adminCheckingPurchasedQuantityGoldAndConfirmPaymentTest() throws Exception {
        System.out.println("\n========== TEST 10 [" + type.label + "]: ADMIN PAYMENT CONFIRMATION ==========");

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

        // Retry-safe: skip dispatch actions if the order was already verified/dispatched in an earlier attempt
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

    private void distributorUpdatingDeliveryDetailsTest() throws Exception {
        System.out.println("\n========== TEST 11 [" + type.label + "]: UPDATE DELIVERY DETAILS ==========");

        String idImage = System.getProperty("user.dir")
                + "/src/test/resources/assets/Aadhaar_Card.jpeg";
        String name = eUtil.readDataFromExcel("Admin", 6, 1);
        String phoneNumber = eUtil.readDataFromExcel("Admin", 7, 1);
        String idNumber = eUtil.readDataFromExcel("Admin", 8, 1);

        requireMobile();
        requireOrderId();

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

    private void adminAcceptingPickerDetails() throws Exception {
        System.out.println("\n========== TEST 12 [" + type.label + "]: ADMIN ACCEPTING PICKER DETAILS ==========");

        requireOrderId();
        String orderIdFromTest7 = OrderID;
        System.out.println("Order ID received from Test 7: " + orderIdFromTest7);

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
        moPage.clickOnPickerDetailsBtnBasedOnOrderIDAndAllActionsInThatPage(driver, orderIdFromTest7);

        System.out.println("Picker Details action completed successfully. Order ID: " + orderIdFromTest7);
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


























// This is EXECUTING only One Business TYPE


//package Checking;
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
//import org.openqa.selenium.StaleElementReferenceException;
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
//import org.testng.annotations.BeforeClass;
//import org.testng.annotations.DataProvider;
//import org.testng.annotations.Listeners;
//import org.testng.annotations.Optional;
//import org.testng.annotations.Parameters;
//import org.testng.annotations.Test;
//
//import com.goldbharath.genericutilities.DriverHolder;
//import com.goldbharath.genericutilities.ExcelFileUtility;
//import com.goldbharath.genericutilities.ListenersImplementationClassWithoutBaseClass;
//import com.goldbharath.genericutilities.PropertyFileUtility;
//import com.goldbharath.genericutilities.RetryAnalyzer;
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
//import com.goldbharath.objectrepository.user.KycAsLLpPage;
//import com.goldbharath.objectrepository.user.KycAsLtdPage;
//import com.goldbharath.objectrepository.user.KycAsProprietorPage;
//import com.goldbharath.objectrepository.user.KycAsPvtLtdPage;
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
///**
// * One class for all four business types (Proprietor, LLP, Ltd, Pvt Ltd).
// *
// * The ONLY thing that changes between them is the business type. Choose it with:
// *   - testng.xml:   <parameter name="businessType" value="LLP"/>
// *   - command line: -DbusinessType=LLP        (used when no testng.xml parameter is given)
// * Accepted values: PROPRIETOR, LLP, LTD, PVT_LTD   (case and spaces/underscores do not matter)
// *
// * Do NOT run the four <test> blocks in parallel: they share one Excel file and one mobile number pool.
// */
//@Listeners(ListenersImplementationClassWithoutBaseClass.class)
//public class All {
//
//    // ------------------------------------------------------------------
//    // Business type: the only thing that differs between the four old classes
//    // ------------------------------------------------------------------
//    public enum BusinessType {
//        PROPRIETOR("Proprietor", 2),
//        LLP("LLP", 5),
//        LTD("Ltd", 8),
//        PVT_LTD("Pvt Ltd", 11);
//
//        final String label;
//        final int excelColumn;   // column in Sheet1 that holds this type's KYC data (rows 34 onwards)
//
//        BusinessType(String label, int excelColumn) {
//            this.label = label;
//            this.excelColumn = excelColumn;
//        }
//
//        static BusinessType from(String text) {
//            String wanted = normalize(text);
//            for (BusinessType t : values()) {
//                if (normalize(t.name()).equals(wanted)) {
//                    return t;
//                }
//            }
//            throw new IllegalArgumentException("Unknown businessType '" + text
//                    + "'. Use one of: PROPRIETOR, LLP, LTD, PVT_LTD");
//        }
//
//        private static String normalize(String s) {
//            return s == null ? "" : s.replaceAll("[^A-Za-z]", "").toUpperCase();
//        }
//    }
//
//    private BusinessType type = BusinessType.PROPRIETOR;
//
//    @BeforeClass(alwaysRun = true)
//    @Parameters({ "businessType" })
//    public void chooseBusinessType(@Optional("") String fromXml) {
//        String chosen = (fromXml != null && !fromXml.trim().isEmpty())
//                ? fromXml
//                : System.getProperty("businessType", "PROPRIETOR");
//        type = BusinessType.from(chosen);
//        System.out.println("\n################ BUSINESS TYPE: " + type.label + " ################");
//    }
//
//    WebDriverUtility wUtil = new WebDriverUtility();
//    PropertyFileUtility pUtil = new PropertyFileUtility();
//    ExcelFileUtility eUtil = new ExcelFileUtility();
//
//    private WebDriver driver;
//    // Instance fields: each <test> block gets its own instance, so business types never share state.
//    private String registeredMobileNumber;
//    private String OrderID;
//
//    private static final String SHEET_NAME = "Sheet1";
//    private static final int WAIT_TIME = 30;
//
//    // ------------------------------------------------------------------
//    // Screen independence (see viewport notes: same page size on every machine)
//    //   -Dviewport.width=1920 -Dviewport.height=1080 -Dheadless=true -Dviewport.fixed=false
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
//                "--force-device-scale-factor=1",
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
//        logDisplayInfo(webDriver);
//
//        DriverHolder.set(webDriver);
//        return webDriver;
//    }
//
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
//    }
//
//    private void waitForPageLoad() {
//        new WebDriverWait(driver, Duration.ofSeconds(WAIT_TIME))
//                .until(webDriver -> ((JavascriptExecutor) webDriver)
//                        .executeScript("return document.readyState").equals("complete"));
//    }
//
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
//    /** Same as safeClick(WebElement) but finds the element itself and retries once if the page re-renders. */
//    private void safeClick(By locator) {
//        for (int attempt = 1; attempt <= 2; attempt++) {
//            try {
//                WebElement element = new WebDriverWait(driver, Duration.ofSeconds(WAIT_TIME))
//                        .until(ExpectedConditions.presenceOfElementLocated(locator));
//                safeClick(element);
//                return;
//            } catch (StaleElementReferenceException e) {
//                if (attempt == 2) {
//                    throw e;
//                }
//            }
//        }
//    }
//
//    /** Prints what the browser actually got, so a failure on another machine can be diagnosed from the log. */
//    private void logDisplayInfo(ChromeDriver webDriver) {
//        try {
//            Object info = webDriver.executeScript(
//                    "return window.innerWidth + 'x' + window.innerHeight + ' @ pixel ratio ' + window.devicePixelRatio;");
//            System.out.println("Viewport in use: " + info + " (target " + VIEW_W + "x" + VIEW_H + ")");
//        } catch (Exception ignored) {
//            // informational only
//        }
//        if (!HEADLESS && !java.awt.GraphicsEnvironment.isHeadless()) {
//            try {
//                java.awt.Dimension screen = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
//                System.out.println("Physical screen: " + screen.width + "x" + screen.height);
//                if (screen.width < VIEW_W || screen.height < VIEW_H) {
//                    System.out.println("Small screen detected: the page is rendered at " + VIEW_W + "x" + VIEW_H
//                            + " by emulation, but only part of it is visible. For the steadiest runs use -Dheadless=true");
//                }
//            } catch (Exception ignored) {
//                // informational only
//            }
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
//    // ------------------------------------------------------------------
//    // Everything that depends on the business type lives in these two helpers
//    // ------------------------------------------------------------------
//
//    private String kycCell(int row) throws Exception {
//        return eUtil.readDataFromExcel(SHEET_NAME, row, type.excelColumn);
//    }
//
//    /** Fills the KYC form for the current business type (first time, or again after admin rejection). */
//    private void submitKyc(boolean afterRejection) throws Exception {
//        switch (type) {
//
//        case PROPRIETOR: {
//            String proprietorName = kycCell(34);
//            String proprietorPan = kycCell(35);
//            String gstNumber = kycCell(36);
//            String bankName = kycCell(37);
//            String accountNumber = kycCell(38);
//            String ifscCode = kycCell(39);
//            String accountHolderName = kycCell(40);
//
//            KycAsProprietorPage page = new KycAsProprietorPage(driver);
//            if (afterRejection) {
//                page.proprietorKycAfterRejecting(driver, proprietorName, proprietorPan, gstNumber,
//                        bankName, accountNumber, ifscCode, accountHolderName);
//            } else {
//                page.proprietorKyc(driver, proprietorName, proprietorPan, gstNumber,
//                        bankName, accountNumber, ifscCode, accountHolderName);
//            }
//            break;
//        }
//
//        case LLP: {
//            String directorName = kycCell(34);
//            String directorMobileNumber = kycCell(35);
//            String directorAadharNumber = kycCell(36);
//            String companyPanNumber = kycCell(37);
//            String companyGstNumber = kycCell(38);
//            String directorCinNumber = kycCell(39);
//            String bankName = kycCell(40);
//            String accountNumber = kycCell(41);
//            String ifscCode = kycCell(42);
//            String accountHolderName = kycCell(43);
//
//            KycAsLLpPage page = new KycAsLLpPage(driver);
//            if (afterRejection) {
//                page.LLpKycAfterRejected(driver, directorName, directorMobileNumber, directorAadharNumber,
//                        companyPanNumber, companyGstNumber, directorCinNumber, bankName, accountNumber,
//                        ifscCode, accountHolderName);
//            } else {
//                page.LLpKyc(driver, directorName, directorMobileNumber, directorAadharNumber,
//                        companyPanNumber, companyGstNumber, directorCinNumber, bankName, accountNumber,
//                        ifscCode, accountHolderName);
//            }
//            break;
//        }
//
//        case LTD: {
//            String name = kycCell(34);
//            String mobileNumber = kycCell(35);
//            String aadharNumber = kycCell(36);
//            String panNumber = kycCell(37);
//            String secondDirectorName = kycCell(38);
//            String gstNumber = kycCell(39);
//            String cinNumber = kycCell(40);
//            String bankName = kycCell(41);
//            String acNumber = kycCell(42);
//            String ifscCode = kycCell(43);
//            String accountHolderName = kycCell(44);
//
//            KycAsLtdPage page = new KycAsLtdPage(driver);
//            if (afterRejection) {
//                page.LtdKycAfterRejected(driver, name, mobileNumber, aadharNumber, panNumber,
//                        secondDirectorName, gstNumber, cinNumber, bankName, acNumber, ifscCode, accountHolderName);
//            } else {
//                page.LtdKyc(driver, name, mobileNumber, aadharNumber, panNumber,
//                        secondDirectorName, gstNumber, cinNumber, bankName, acNumber, ifscCode, accountHolderName);
//            }
//            break;
//        }
//
//        case PVT_LTD: {
//            String name = kycCell(34);
//            String mobileNumber = kycCell(35);
//            String aadharNumber = kycCell(36);
//            String panNumber = kycCell(37);
//            String secondDirectorName = kycCell(38);
//            String gstNumber = kycCell(39);
//            String cinNumber = kycCell(40);
//            String bankName = kycCell(41);
//            String acNumber = kycCell(42);
//            String ifscCode = kycCell(43);
//            String accountHolderName = kycCell(44);
//
//            KycAsPvtLtdPage page = new KycAsPvtLtdPage(driver);
//            if (afterRejection) {
//                page.PvtLtdKycAfterRejected(driver, name, mobileNumber, aadharNumber, panNumber,
//                        secondDirectorName, gstNumber, cinNumber, bankName, acNumber, ifscCode, accountHolderName);
//            } else {
//                page.PvtLtdKyc(driver, name, mobileNumber, aadharNumber, panNumber,
//                        secondDirectorName, gstNumber, cinNumber, bankName, acNumber, ifscCode, accountHolderName);
//            }
//            break;
//        }
//
//        default:
//            throw new IllegalStateException("Unhandled business type: " + type);
//        }
//    }
//
//    /** Admin side: each business type has its own limit-editing method on BusinessInformationPage. */
//    private void giveGoldAndSilverLimit(BusinessInformationPage page, String silverLimit, String goldLimit)
//            throws Exception {
//        switch (type) {
//        case PROPRIETOR:
//            page.editingAndGivingSilverAndGoldLimit(silverLimit, goldLimit);
//            break;
//        case LLP:
//            page.editingAndGivingSilverAndGoldLimitForLLP(silverLimit, goldLimit);
//            break;
//        case LTD:
//        case PVT_LTD:
//            page.editingAndGivingSilverAndGoldLimitForLtd(silverLimit, goldLimit);
//            break;
//        default:
//            throw new IllegalStateException("Unhandled business type: " + type);
//        }
//    }
//
//    // Test Data Provider (mobile number pool, unchanged)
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
//        System.out.println("\n========== TEST 1 [" + type.label + "]: USER REGISTRATION ==========");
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
//    }
//
//    // Test 2: User Login and KYC (type specific)
//
//    @Test(priority = 2, dependsOnMethods = "RegisteringToGoldbharathTest", retryAnalyzer = RetryAnalyzer.class)
//    public void loginUpdatingKycTest() throws Exception {
//        System.out.println("\n========== TEST 2 [" + type.label + "]: LOGIN AND KYC ==========");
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
//        new DashboardPage(driver).clickOnUserProfileImageAndLogoutLink(driver);
//        new UserProfilePage(driver).clickOnKycLink();
//
//        submitKyc(false);
//
//        System.out.println("KYC completed successfully. Mobile: " + registeredMobileNumber);
//    }
//
//    // Test 3: Admin rejects distributor KYC
//
//    @Test(priority = 3, dependsOnMethods = "loginUpdatingKycTest", retryAnalyzer = RetryAnalyzer.class)
//    public void loginToAdminRejectingDistributorKycTest() throws Exception {
//        System.out.println("\n========== TEST 3 [" + type.label + "]: ADMIN REJECTING DISTRIBUTOR KYC ==========");
//
//        requireMobile();
//
//        String adminUrl = pUtil.readDataFromPropertyFile("adminurl");
//        String username = pUtil.readDataFromPropertyFile("adminusername");
//        String password = pUtil.readDataFromPropertyFile("adminpassword");
//        // NOTE: all four original classes read the owner name from column 2 (the Proprietor column). Kept as is.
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
//        safeClick(adminDashboardPage.getAllDistributorLnk());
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
//    // Test 4: Distributor updates the rejected KYC (type specific)
//
//    @Test(priority = 4, dependsOnMethods = "loginToAdminRejectingDistributorKycTest", retryAnalyzer = RetryAnalyzer.class)
//    public void loginUpdatingRejectedKycTest() throws Exception {
//        System.out.println("\n========== TEST 4 [" + type.label + "]: DISTRIBUTOR UPDATING REJECTED KYC ==========");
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
//        new DashboardPage(driver).clickOnUserProfileImageAndLogoutLink(driver);
//        new UserProfilePage(driver).clickOnKycLink();
//
//        submitKyc(true);
//
//        System.out.println("KYC completed successfully. Mobile: " + registeredMobileNumber);
//    }
//
//    // Test 5: Admin KYC approval and Gold/Silver limits (type specific limit method)
//
//    @Test(priority = 5, dependsOnMethods = "loginUpdatingRejectedKycTest", retryAnalyzer = RetryAnalyzer.class)
//    public void loginToAdminApproveKycAndGivingGoldAndSilverLimitTest() throws Exception {
//        System.out.println("\n========== TEST 5 [" + type.label + "]: ADMIN ACCEPTING DISTRIBUTOR KYC ==========");
//
//        requireMobile();
//
//        String adminUrl = pUtil.readDataFromPropertyFile("adminurl");
//        String username = pUtil.readDataFromPropertyFile("adminusername");
//        String password = pUtil.readDataFromPropertyFile("adminpassword");
//        String ownerName = eUtil.readDataFromExcel(SHEET_NAME, 34, 2);   // same as the original classes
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
//        safeClick(adminDashboardPage.getAllDistributorLnk());
//
//        ManageDistributorPage manageDistributorPage = new ManageDistributorPage(driver);
//        manageDistributorPage.clickOnRecentlyRegisteredAndKycCompletedDistributor(
//                driver, registeredMobileNumber, ownerName);
//
//        new DistributorDetailsPage(driver).acceptingDistributorKycDetails();
//
//        manageDistributorPage.clickOnRecentlyRegisteredDistributorEditButton(driver, registeredMobileNumber);
//
//        giveGoldAndSilverLimit(new BusinessInformationPage(driver), silverLimit, goldLimit);
//
//        System.out.println("Admin flow completed successfully.");
//        System.out.println("Business type: " + type.label);
//        System.out.println("Mobile: " + registeredMobileNumber);
//        System.out.println("Gold Limit: " + goldLimit);
//        System.out.println("Silver Limit: " + silverLimit);
//
//        Thread.sleep(2000);
//        new LogoutPage(driver).logoutOfApplication();
//    }
//
//    // Test 6: Distributor Gold Booking
//
//    @Test(priority = 6, dependsOnMethods = "loginToAdminApproveKycAndGivingGoldAndSilverLimitTest", retryAnalyzer = RetryAnalyzer.class)
//    public void distributorBookingGoldTest() throws Exception {
//        System.out.println("\n========== TEST 6 [" + type.label + "]: DISTRIBUTOR GOLD BOOKING ==========");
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
//    @Test(priority = 7, dependsOnMethods = "distributorBookingGoldTest", retryAnalyzer = RetryAnalyzer.class)
//    public void distributorBuyingGoldTest() throws Exception {
//        String serialNo = "1";
//        String transactionImage = System.getProperty("user.dir")
//                + "/src/test/resources/assets/Customer_Transaction_History_Report_Example.png";
//        String transactionIdNum = eUtil.readDataFromExcel("User", 1, 0);
//
//        System.out.println("\n========== TEST 7 [" + type.label + "]: DISTRIBUTOR GOLD BUYING ==========");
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
//    @Test(priority = 8, dependsOnMethods = "distributorBuyingGoldTest", retryAnalyzer = RetryAnalyzer.class)
//    public void adminCheckingPurchasedQuantityGoldAndDeclinePaymentTest() throws Exception {
//        System.out.println("\n========== TEST 8 [" + type.label + "]: ADMIN PAYMENT DECLINE ==========");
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
//    @Test(priority = 9, dependsOnMethods = "adminCheckingPurchasedQuantityGoldAndDeclinePaymentTest", retryAnalyzer = RetryAnalyzer.class)
//    public void distributorReUploadingPaymentDetailsTest() throws Exception {
//        System.out.println("\n========== TEST 9 [" + type.label + "]: RE-UPLOAD PAYMENT DETAILS ==========");
//
//        String transactionImage = System.getProperty("user.dir")
//                + "/src/test/resources/assets/Customer_Transaction_History_Report_Example.png";
//        String transactionIdNum = eUtil.readDataFromExcel("User", 1, 0);
//
//        requireMobile();
//        requireOrderId();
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
//    @Test(priority = 10, dependsOnMethods = "distributorReUploadingPaymentDetailsTest", retryAnalyzer = RetryAnalyzer.class)
//    public void adminCheckingPurchasedQuantityGoldAndConfirmPaymentTest() throws Exception {
//        System.out.println("\n========== TEST 10 [" + type.label + "]: ADMIN PAYMENT CONFIRMATION ==========");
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
//        // Retry-safe: skip dispatch actions if the order was already verified/dispatched in an earlier attempt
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
//    @Test(priority = 11, dependsOnMethods = "adminCheckingPurchasedQuantityGoldAndConfirmPaymentTest", retryAnalyzer = RetryAnalyzer.class)
//    public void distributorUpdatingDeliveryDetailsTest() throws Exception {
//        System.out.println("\n========== TEST 11 [" + type.label + "]: UPDATE DELIVERY DETAILS ==========");
//
//        String idImage = System.getProperty("user.dir")
//                + "/src/test/resources/assets/Aadhaar_Card.jpeg";
//        String name = eUtil.readDataFromExcel("Admin", 6, 1);
//        String phoneNumber = eUtil.readDataFromExcel("Admin", 7, 1);
//        String idNumber = eUtil.readDataFromExcel("Admin", 8, 1);
//
//        requireMobile();
//        requireOrderId();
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
//    @Test(priority = 12, dependsOnMethods = "distributorUpdatingDeliveryDetailsTest", retryAnalyzer = RetryAnalyzer.class)
//    public void adminAcceptingPickerDetails() throws Exception {
//        System.out.println("\n========== TEST 12 [" + type.label + "]: ADMIN ACCEPTING PICKER DETAILS ==========");
//
//        requireOrderId();
//        String orderIdFromTest7 = OrderID;
//        System.out.println("Order ID received from Test 7: " + orderIdFromTest7);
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
//        moPage.clickOnPickerDetailsBtnBasedOnOrderIDAndAllActionsInThatPage(driver, orderIdFromTest7);
//
//        System.out.println("Picker Details action completed successfully. Order ID: " + orderIdFromTest7);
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
