package TimeSaving;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.PageLoadStrategy;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.ITestResult;
import org.testng.annotations.AfterClass;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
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

    // ---- Speed switches (override with -Dreuse=false / -Dheadless=true) ----
    private static final boolean REUSE_SESSION = Boolean.parseBoolean(System.getProperty("reuse", "true"));
    private static final boolean HEADLESS      = Boolean.parseBoolean(System.getProperty("headless", "false"));

    private static final String SHEET_NAME = "Sheet1";
    private static final int WAIT_TIME = 20;

    private final WebDriverUtility wUtil = new WebDriverUtility();
    private final PropertyFileUtility pUtil = new PropertyFileUtility();
    private final ExcelFileUtility eUtil = new ExcelFileUtility();

    // Active driver for the running test + two long-lived sessions
    private WebDriver driver;
    private WebDriver userDriver;
    private WebDriver adminDriver;
    private boolean userLoggedIn;
    private boolean adminLoggedIn;

    private static String registeredMobileNumber;
    private static String OrderID;

    // Read once, not in every test
    private String userUrl, adminUrl, userOtp, adminUser, adminPass;

    private static final String TXN_IMAGE = System.getProperty("user.dir")
            + "/src/test/resources/assets/Customer_Transaction_History_Report_Example.png";
    private static final String ID_IMAGE = System.getProperty("user.dir")
            + "/src/test/resources/assets/Aadhaar_Card.jpeg";

    // ------------------------------------------------------------------
    // Setup / teardown
    // ------------------------------------------------------------------

    @BeforeClass
    public void setUpOnce() throws Exception {
        WebDriverManager.chromedriver().setup();   // once per class instead of once per test
        userUrl   = pUtil.readDataFromPropertyFile("userurl");
        adminUrl  = pUtil.readDataFromPropertyFile("adminurl");
        userOtp   = pUtil.readDataFromPropertyFile("userotp");
        adminUser = pUtil.readDataFromPropertyFile("adminusername");
        adminPass = pUtil.readDataFromPropertyFile("adminpassword");
    }

    @AfterMethod(alwaysRun = true)
    public void afterEachTest(ITestResult result) {
        // Listener screenshot has already run by now.
        if (!REUSE_SESSION) {
            quit(driver);
            userDriver = null;
            adminDriver = null;
            userLoggedIn = false;
            adminLoggedIn = false;
        } else if (result.getStatus() == ITestResult.FAILURE) {
            // A failed test may leave the browser in a bad state: start fresh next time
            if (driver == userDriver) {
                quit(userDriver);
                userDriver = null;
                userLoggedIn = false;
            } else if (driver == adminDriver) {
                quit(adminDriver);
                adminDriver = null;
                adminLoggedIn = false;
            } else {
                quit(driver);
            }
        }
        driver = null;
    }

    @AfterClass(alwaysRun = true)
    public void tearDownAll() {
        quit(userDriver);
        quit(adminDriver);
        userDriver = null;
        adminDriver = null;
        DriverHolder.clear();
    }

    private void quit(WebDriver d) {
        if (d != null) {
            try {
                d.quit();
            } catch (Exception e) {
                System.out.println("Browser close issue: " + e.getMessage());
            }
        }
    }

    // ------------------------------------------------------------------
    // Browser helpers
    // ------------------------------------------------------------------

    private WebDriver createChromeDriver() {
        ChromeOptions options = new ChromeOptions();
        options.setPageLoadStrategy(PageLoadStrategy.EAGER);   // don't wait for every image/ad/font
        options.addArguments("--disable-gpu", "--window-size=1920,1080",
                "--disable-notifications", "--disable-popup-blocking", "--disable-infobars",
                "--disable-extensions", "--no-sandbox", "--disable-dev-shm-usage",
                "--disable-features=HttpsUpgrades,HttpsFirstBalancedModeAutoEnable,HttpsFirstModeV2ForEngagedSites",
                "--unsafely-treat-insecure-origin-as-secure=http://stg.goldbharat.com");
        if (HEADLESS) {
            options.addArguments("--headless=new");
        }

        Map<String, Object> prefs = new HashMap<>();
        prefs.put("https_first_mode_enabled", false);
        options.setExperimentalOption("prefs", prefs);

        WebDriver d = new ChromeDriver(options);
        d.manage().window().maximize();
        // Short implicit wait: explicit waits do the real work, and long implicit waits
        // make every "element not found" check (try/catch, findElements) cost 5s.
        d.manage().timeouts().implicitlyWait(Duration.ofSeconds(2));
        return d;
    }

    private void waitForPageLoad() {
        new WebDriverWait(driver, Duration.ofSeconds(WAIT_TIME))
                .until(d -> "complete".equals(((JavascriptExecutor) d).executeScript("return document.readyState"))
                        || "interactive".equals(((JavascriptExecutor) d).executeScript("return document.readyState")));
    }

    /** Opens (or reuses) the user browser and makes sure we are logged in. */
    private void openUserSession() throws Exception {
        if (!REUSE_SESSION || userDriver == null) {
            quit(userDriver);
            userDriver = createChromeDriver();
            userLoggedIn = false;
        }
        driver = userDriver;
        DriverHolder.set(driver);

        driver.get(userUrl);
        waitForPageLoad();

        if (!userLoggedIn) {
            new WelcomePage(driver).clickOnLoginLink();
            new LoginPage(driver).LoginToApplication(driver, registeredMobileNumber, userOtp);
            waitForPageLoad();
            userLoggedIn = true;
        }
    }

    /** Opens (or reuses) the admin browser and makes sure we are logged in. 
     * @throws Exception */
    private void openAdminSession() throws Exception {
        if (!REUSE_SESSION || adminDriver == null) {
            quit(adminDriver);
            adminDriver = createChromeDriver();
            adminLoggedIn = false;
        }
        driver = adminDriver;
        DriverHolder.set(driver);

        driver.get(adminUrl);
        waitForPageLoad();

        if (!adminLoggedIn) {
            new com.goldbharath.objectrepository.admin.LoginPage(driver).loginToAdmin(adminUser, adminPass);
            waitForPageLoad();
            adminLoggedIn = true;
        }
    }

    private void requireMobile() {
        Assert.assertNotNull(registeredMobileNumber, "Registered mobile number is NULL.");
        Assert.assertFalse(registeredMobileNumber.trim().isEmpty(), "Registered mobile number is EMPTY.");
    }

    private void requireOrderId() {
        Assert.assertNotNull(OrderID, "Order ID is NULL.");
        Assert.assertFalse(OrderID.trim().isEmpty(), "Order ID is EMPTY.");
        OrderID = OrderID.trim();
    }

    private void clickRegisterButton() {
        By registerButton = By.xpath("//button[normalize-space()='Register']");
        new WebDriverWait(driver, Duration.ofSeconds(WAIT_TIME))
                .until(ExpectedConditions.elementToBeClickable(registerButton)).click();
    }

    // ------------------------------------------------------------------
    // Data provider
    // ------------------------------------------------------------------

    @DataProvider(name = "mobileNumbers")
    public Object[][] mobileNumbers() throws Exception {
        List<String> mobileNumbers = new ArrayList<>();

        for (int row = 10; row <= 29; row++) {
            String mobileNumber = eUtil.readDataFromExcel(SHEET_NAME, row, 1);
            if (mobileNumber != null && !mobileNumber.trim().isEmpty()) {
                mobileNumbers.add(mobileNumber.trim());
            }
        }

        if (mobileNumbers.isEmpty()) {
            throw new Exception("No mobile numbers found in Excel rows 10 to 29.");
        }
        return new Object[][] { { mobileNumbers } };
    }

    // ------------------------------------------------------------------
    // Tests
    // ------------------------------------------------------------------

    // Test 1: User Registration (needs a clean, logged-out browser)
    @Test(priority = 1, dataProvider = "mobileNumbers")
    public void RegisteringToGoldbharathTest(List<String> mobileNumbers) throws Exception {
        System.out.println("\n========== TEST 1: USER REGISTRATION ==========");

        String businessName = eUtil.readDataFromExcel(SHEET_NAME, 1, 1);
        String personName = eUtil.readDataFromExcel(SHEET_NAME, 2, 1);
        String email = eUtil.readDataFromExcel(SHEET_NAME, 3, 1);
        String date = eUtil.readDataFromExcel(SHEET_NAME, 5, 1);
        String pincode = eUtil.readDataFromExcel(SHEET_NAME, 6, 1);
        String address = eUtil.readDataFromExcel(SHEET_NAME, 7, 1);

        driver = createChromeDriver();
        DriverHolder.set(driver);

        driver.get(userUrl);
        waitForPageLoad();
        clickRegisterButton();

        registeredMobileNumber = new RegisterPage(driver).registeringToGoldbharathApplication(
                driver, businessName, personName, email, mobileNumbers, date, pincode, address);

        requireMobile();
        System.out.println("Registration successful. Mobile: " + registeredMobileNumber);

        // Registration browser is not reused (afterEachTest quits it via the generic branch)
        quit(driver);
        driver = null;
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

        openUserSession();

        new DashboardPage(driver).clickOnUserProfileImageAndLogoutLink(driver);
        new UserProfilePage(driver).clickOnKycLink();
        new KycAsProprietorPage(driver).proprietorKyc(driver, proprietorName, proprietorPan,
                gstNumber, bankName, accountNumber, ifscCode, accountHolderName);

        System.out.println("KYC completed successfully. Mobile: " + registeredMobileNumber);
    }

    // Test 3: Admin rejects KYC
    @Test(priority = 3, dependsOnMethods = "loginUpdatingKycTest")
    public void loginToAdminRejectingDistributorKycTest() throws Exception {
        System.out.println("\n========== TEST 3: ADMIN REJECTING DISTRIBUTOR KYC ==========");
        requireMobile();

        String ownerName = eUtil.readDataFromExcel(SHEET_NAME, 34, 2);

        openAdminSession();

        com.goldbharath.objectrepository.admin.DashboardPage adminDashboardPage =
                new com.goldbharath.objectrepository.admin.DashboardPage(driver);

        new WebDriverWait(driver, Duration.ofSeconds(WAIT_TIME))
                .until(ExpectedConditions.elementToBeClickable(adminDashboardPage.getAllDistributorLnk())).click();

        ManageDistributorPage manageDistributorPage = new ManageDistributorPage(driver);
        manageDistributorPage.clickOnRecentlyRegisteredAndKycCompletedDistributor(
                driver, registeredMobileNumber, ownerName);

        new DistributorDetailsPage(driver).rejectingDistributorKycDetails();

        waitForPageLoad();
        manageDistributorPage.clickOnDistributorNameBasedOnMobileNumber(driver, registeredMobileNumber);

        waitForPageLoad();
        new DistributorDetailsPage(driver).checkingRejectedStatus(driver);
    }

    // Test 4: User re-submits rejected KYC
    @Test(priority = 4, dependsOnMethods = "loginToAdminRejectingDistributorKycTest")
    public void loginUpdatingRejectedKycTest() throws Exception {
        System.out.println("\n========== TEST 4: DISTRIBUTOR UPDATING REJECTED KYC ==========");
        requireMobile();

        String proprietorName = eUtil.readDataFromExcel(SHEET_NAME, 34, 2);
        String proprietorPan = eUtil.readDataFromExcel(SHEET_NAME, 35, 2);
        String gstNumber = eUtil.readDataFromExcel(SHEET_NAME, 36, 2);
        String bankName = eUtil.readDataFromExcel(SHEET_NAME, 37, 2);
        String accountNumber = eUtil.readDataFromExcel(SHEET_NAME, 38, 2);
        String ifscCode = eUtil.readDataFromExcel(SHEET_NAME, 39, 2);
        String accountHolderName = eUtil.readDataFromExcel(SHEET_NAME, 40, 2);

        openUserSession();

        new DashboardPage(driver).clickOnUserProfileImageAndLogoutLink(driver);
        new UserProfilePage(driver).clickOnKycLink();
        new KycAsProprietorPage(driver).proprietorKycAfterRejecting(driver, proprietorName, proprietorPan,
                gstNumber, bankName, accountNumber, ifscCode, accountHolderName);

        System.out.println("Rejected KYC re-submitted. Mobile: " + registeredMobileNumber);
    }

    // Test 5: Admin approves KYC and sets gold/silver limits
    @Test(priority = 5, dependsOnMethods = "loginUpdatingRejectedKycTest")
    public void loginToAdminApproveKycAndGivingGoldAndSilverLimitTest() throws Exception {
        System.out.println("\n========== TEST 5: ADMIN ACCEPTING DISTRIBUTOR KYC ==========");
        requireMobile();

        String ownerName = eUtil.readDataFromExcel(SHEET_NAME, 34, 2);
        String goldLimit = eUtil.readDataFromExcel(SHEET_NAME, 48, 1);
        String silverLimit = eUtil.readDataFromExcel(SHEET_NAME, 49, 1);

        Assert.assertNotNull(goldLimit, "Gold limit is NULL in Excel.");
        Assert.assertFalse(goldLimit.trim().isEmpty(), "Gold limit is EMPTY in Excel.");
        Assert.assertNotNull(silverLimit, "Silver limit is NULL in Excel.");
        Assert.assertFalse(silverLimit.trim().isEmpty(), "Silver limit is EMPTY in Excel.");

        openAdminSession();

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

        System.out.println("Admin flow completed. Mobile: " + registeredMobileNumber
                + " | Gold: " + goldLimit + " | Silver: " + silverLimit);

        waitForPageLoad();
        new LogoutPage(driver).logoutOfApplication();
        adminLoggedIn = false;   // logged out, so the next admin test must log in again
    }

    // Test 6: Distributor books gold
    @Test(priority = 6, dependsOnMethods = "loginToAdminApproveKycAndGivingGoldAndSilverLimitTest")
    public void distributorBookingGoldTest() throws Exception {
        System.out.println("\n========== TEST 6: DISTRIBUTOR GOLD BOOKING ==========");
        requireMobile();

        openUserSession();

        new DashboardPage(driver).clickOnBookGoldBtn(driver);
        waitForPageLoad();

        new BookGoldPage(driver).fetchingGoldLivePriceAndBookingGold(driver);

        System.out.println("Gold booking completed. Mobile: " + registeredMobileNumber);
    }

    // Test 7: Distributor buys gold and uploads payment document
    @Test(priority = 7, dependsOnMethods = "distributorBookingGoldTest")
    public void distributorBuyingGoldTest() throws Exception {
        System.out.println("\n========== TEST 7: DISTRIBUTOR GOLD BUYING ==========");
        requireMobile();

        String serialNo = "1";
        String transactionIdNum = eUtil.readDataFromExcel("User", 1, 0);

        openUserSession();

        new DashboardPage(driver).clickOnBuyGoldBtn(driver);
        waitForPageLoad();

        new whatWouldYouLikeToBuyPage(driver).getGoldCoinsEle().click();
        waitForPageLoad();

        BuildYourGoldCoinCombinationPage bPage = new BuildYourGoldCoinCombinationPage(driver);
        bPage.increaseGoldGramsAccToWeight(driver, "1", 1);
        bPage.increaseGoldGramsAccToWeight(driver, "2", 2);
        bPage.increaseGoldGramsAccToWeight(driver, "5", 1);
        bPage.increaseGoldGramsAccToWeight(driver, "10", 2);
        bPage.increaseGoldGramsAccToWeight(driver, "20", 1);
        bPage.increaseGoldGramsAccToWeight(driver, "50", 1);
        bPage.increaseGoldGramsAccToWeight(driver, "100", 1);

        bPage.getContinueBtn().click();
        waitForPageLoad();

        new ReviewYourGoldOrderPage(driver).takeAllDetailsAndClickProceedBtn(driver);
        waitForPageLoad();

        GoldCoinsOrdersHistoryPage gPage = new GoldCoinsOrdersHistoryPage(driver);
        gPage.GetAllOrderDetailsBasedOnSerialNo(driver, serialNo);

        OrderID = gPage.GetOrderIdBasedOnSerialNo(driver, serialNo);
        requireOrderId();
        System.out.println("Order ID generated: " + OrderID);

        gPage.clickOnUpdatePaymentDocumentBtnBasedOnOrderID(driver, OrderID);

        new UploadTransactionDetailsForGoldCoinsPage(driver)
                .uploadingTransactionDetails(TXN_IMAGE, transactionIdNum);

        gPage.successMsgValidation(driver, OrderID);

        System.out.println("Gold purchase and payment upload completed. Order ID: " + OrderID);
    }

    // Test 8: Admin declines payment
    @Test(priority = 8, dependsOnMethods = "distributorBuyingGoldTest")
    public void adminCheckingPurchasedQuantityGoldAndDeclinePaymentTest() throws Exception {
        System.out.println("\n========== TEST 8: ADMIN PAYMENT DECLINE ==========");
        requireOrderId();

        String reason = eUtil.readDataFromExcel("Admin", 2, 1);

        openAdminSession();

        new com.goldbharath.objectrepository.admin.DashboardPage(driver).clickOnManageOrdersLnk();
        waitForPageLoad();

        ManageOrdersPage moPage = new ManageOrdersPage(driver);
        moPage.checkingRecentlyBuyedCoinsDetailsDecline(driver, OrderID, reason);

        // findElements never throws, and the explicit wait ends as soon as the badge shows up
        By declined = By.xpath("//td[.='" + OrderID + "']/following-sibling::td/a[.='Payment Declined']");
        try {
            new WebDriverWait(driver, Duration.ofSeconds(5))
                    .until(ExpectedConditions.visibilityOfElementLocated(declined));
            System.out.println("Declined Msg Displayed");
        } catch (Exception e) {
            System.out.println("Declined Msg Not Displayed");
        }
    }

    // Test 9: Distributor re-uploads payment details
    @Test(priority = 9, dependsOnMethods = "adminCheckingPurchasedQuantityGoldAndDeclinePaymentTest")
    public void distributorReUploadingPaymentDetailsTest() throws Exception {
        System.out.println("\n========== TEST 9: RE-UPLOAD PAYMENT DETAILS ==========");
        requireMobile();
        requireOrderId();

        String transactionIdNum = eUtil.readDataFromExcel("User", 1, 0);

        openUserSession();

        DashboardPage dbPage = new DashboardPage(driver);
        dbPage.getUserProfileImg().click();
        dbPage.getCoinOrdersLnk().click();
        waitForPageLoad();

        new GoldCoinsOrdersHistoryPage(driver)
                .clickOnReUploadPaymentDocumentBtnBasedOnOrderID(driver, OrderID);

        new UploadTransactionDetailsForGoldCoinsPage(driver)
                .ReUploadingTransactionDetails(driver, TXN_IMAGE, transactionIdNum);

        System.out.println("Re-uploaded transaction image and number");
    }

    // Test 10: Admin confirms payment and dispatches
    @Test(priority = 10, dependsOnMethods = "distributorReUploadingPaymentDetailsTest")
    public void adminCheckingPurchasedQuantityGoldAndConfirmPaymentTest() throws Exception {
        System.out.println("\n========== TEST 10: ADMIN PAYMENT CONFIRMATION ==========");
        requireOrderId();

        String deliveryMsg = eUtil.readDataFromExcel("Admin", 2, 1);
        String daysToDeliver = wUtil.generateNextDaysDateAndTimeBasedOnIndex(3);

        openAdminSession();

        new com.goldbharath.objectrepository.admin.DashboardPage(driver).clickOnManageOrdersLnk();
        waitForPageLoad();

        ManageOrdersPage moPage = new ManageOrdersPage(driver);
        moPage.checkingRecentlyBuyedCoinsDetailsAccepting(driver, OrderID);

        boolean verified = moPage.clickOnVerifyOrderBtnBasedOnOrderID(driver, OrderID);
        System.out.println("Verify Order button clicked: " + verified);

        if (verified) {
            moPage.allActionsInConfirmDispatchPageInLLpPage(deliveryMsg, daysToDeliver);
            System.out.println("Dispatch confirmation form completed.");
        }

        moPage.confirmingOrderStatus(driver, OrderID);
    }

    // Test 11: Distributor updates delivery details
    @Test(priority = 11, dependsOnMethods = "adminCheckingPurchasedQuantityGoldAndConfirmPaymentTest")
    public void distributorUpdatingDeliveryDetailsTest() throws Exception {
        System.out.println("\n========== TEST 11: UPDATE DELIVERY DETAILS ==========");
        requireMobile();
        requireOrderId();

        String name = eUtil.readDataFromExcel("Admin", 6, 1);
        String phoneNumber = eUtil.readDataFromExcel("Admin", 7, 1);
        String idNumber = eUtil.readDataFromExcel("Admin", 8, 1);

        openUserSession();

        DashboardPage dbPage = new DashboardPage(driver);
        dbPage.getUserProfileImg().click();
        dbPage.getCoinOrdersLnk().click();
        waitForPageLoad();

        new GoldCoinsOrdersHistoryPage(driver)
                .clickOnUpdateDeliveryDetailsBtnBasedOnOrderID(driver, OrderID);

        new UpdateDeliveryDetailsPage(driver)
                .updatingDeliveryDetails(driver, name, phoneNumber, idNumber, ID_IMAGE);

        System.out.println("Delivery details updated. Order ID: " + OrderID);
    }

    // Test 12: Admin accepts picker details
    @Test(priority = 12, dependsOnMethods = "distributorUpdatingDeliveryDetailsTest")
    public void adminAcceptingPickerDetails() throws Exception {
        System.out.println("\n========== TEST 12: ADMIN ACCEPTING PICKER DETAILS ==========");
        requireOrderId();

        openAdminSession();

        new com.goldbharath.objectrepository.admin.DashboardPage(driver).clickOnManageOrdersLnk();
        waitForPageLoad();

        ManageOrdersPage moPage = new ManageOrdersPage(driver);
        moPage.clickOnCoinsLnk(driver);
        moPage.clickOnPickerDetailsBtnBasedOnOrderIDAndAllActionsInThatPage(driver, OrderID);

        System.out.println("Picker details action completed. Order ID: " + OrderID);
    }
}
