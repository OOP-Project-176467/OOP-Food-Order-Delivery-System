package com.fooddelivery.service;

import com.fooddelivery.exception.AuthenticationException;
import com.fooddelivery.exception.InvalidInputException;
import com.fooddelivery.exception.InvalidOperationException;
import com.fooddelivery.model.restaurant.Restaurant;
import com.fooddelivery.model.user.Chef;
import com.fooddelivery.model.user.Manager;
import com.fooddelivery.model.user.RestaurantStaff;
import com.fooddelivery.model.user.Staff;
import com.fooddelivery.util.PasswordUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StaffManagementServiceTest {
    private DataStore dataStore;
    private StaffManagementService staffManagementService;
    private Manager manager;
    private Restaurant res1;
    private Restaurant res2;

    @BeforeEach
    void setUp() throws Exception {
        dataStore = new DataStore();
        staffManagementService = new StaffManagementService(dataStore);
        manager = (Manager) dataStore.authenticate("manager", DataStore.DEFAULT_PASSWORD);
        res1 = dataStore.findRestaurantById("RES_1").orElseThrow();
        res2 = dataStore.findRestaurantById("RES_2").orElseThrow();
    }

    @Test
    void testCreateStaffAndChefAccount_ValidManager_ShouldUseSharedUserIdAndDefaultPassword() throws Exception {
        String expectedStaffUsername = staffManagementService.previewNextUsername(StaffManagementService.ACCOUNT_TYPE_STAFF);
        Staff firstStaff = staffManagementService.createStaffAccount(manager, res1, "", "");
        String expectedChefUsername = staffManagementService.previewNextUsername(StaffManagementService.ACCOUNT_TYPE_CHEF);
        Chef firstChef = staffManagementService.createChefAccount(manager, res1, "chef_custom@mail.com", "0909888777");
        Staff secondStaff = staffManagementService.createStaffAccount(manager, res2, "", "");

        // Shared User ID sequence: USER_<id> matches staff_<id> / chef_<id> with no collisions across roles
        String staffIdNum = firstStaff.getUserId().substring("USER_".length());
        String chefIdNum = firstChef.getUserId().substring("USER_".length());
        String secondStaffIdNum = secondStaff.getUserId().substring("USER_".length());

        assertEquals(expectedStaffUsername, firstStaff.getUserName());
        assertEquals("staff_" + staffIdNum, firstStaff.getUserName());
        assertEquals(firstStaff.getUserId(), firstStaff.getStaffId());
        assertEquals(firstStaff.getUserName() + "@fooddelivery.com", firstStaff.getEmail());
        assertEquals("RES_1", firstStaff.getRestaurantId());
        assertSame(firstStaff, dataStore.authenticate(firstStaff.getUserName(), "123456"));

        assertEquals(expectedChefUsername, firstChef.getUserName());
        assertEquals("chef_" + chefIdNum, firstChef.getUserName());
        assertEquals(Integer.parseInt(staffIdNum) + 1, Integer.parseInt(chefIdNum));
        assertEquals("chef_custom@mail.com", firstChef.getEmail());
        assertEquals("0909888777", firstChef.getPhone());
        assertEquals("RES_1", firstChef.getRestaurantId());
        assertSame(firstChef, dataStore.authenticate(firstChef.getUserName(), "123456"));

        assertEquals("staff_" + secondStaffIdNum, secondStaff.getUserName());
        assertEquals(Integer.parseInt(chefIdNum) + 1, Integer.parseInt(secondStaffIdNum));
        assertEquals("RES_2", secondStaff.getRestaurantId());
    }

    @Test
    void testProvisionAccount_OtherManagersRestaurantOrNull_ShouldThrowInvalidOperation() throws Exception {
        Manager otherManager = new Manager("other_mgr", PasswordUtil.hash("123456"), "u@mail.com", "0901112222");
        dataStore.registerUser(otherManager);

        assertThrows(InvalidOperationException.class,
                () -> staffManagementService.createStaffAccount(otherManager, res1, "", ""));
        assertThrows(InvalidOperationException.class,
                () -> staffManagementService.createStaffAccount(otherManager, null, "", ""));
    }

    @Test
    void testProvisionAccount_InvalidEmailOrPhone_ShouldThrowInvalidInput() {
        assertThrows(InvalidInputException.class,
                () -> staffManagementService.createStaffAccount(manager, res1, "not-an-email", ""));
        assertThrows(InvalidInputException.class,
                () -> staffManagementService.createChefAccount(manager, res1, "", "123"));
        assertThrows(InvalidInputException.class,
                () -> staffManagementService.provisionAccount(manager, res1, "Manager", "", ""));
    }

    @Test
    void testGetManagedTeam_PerRestaurantAndRoleFilter_ShouldIsolateByRestaurant() throws Exception {
        Staff r1Staff = staffManagementService.createStaffAccount(manager, res1, "", "");
        Chef r1Chef = staffManagementService.createChefAccount(manager, res1, "", "");
        staffManagementService.createStaffAccount(manager, res2, "", "");

        List<RestaurantStaff> allR1 = staffManagementService.getManagedTeam(manager, res1, StaffManagementService.FILTER_ALL);
        List<RestaurantStaff> onlyStaffR1 = staffManagementService.getManagedTeam(manager, res1, StaffManagementService.FILTER_STAFF);
        List<RestaurantStaff> onlyChefsR1 = staffManagementService.getManagedTeam(manager, res1, StaffManagementService.FILTER_CHEF);
        List<RestaurantStaff> allR2 = staffManagementService.getManagedTeam(manager, res2, StaffManagementService.FILTER_ALL);

        assertEquals(2, allR1.size());
        assertEquals(1, onlyStaffR1.size());
        assertSame(r1Staff, onlyStaffR1.get(0));
        assertEquals(1, onlyChefsR1.size());
        assertSame(r1Chef, onlyChefsR1.get(0));
        assertEquals(1, allR2.size());
    }

    @Test
    void testManageAccount_LockResetDelete_ShouldWorkForOwnedRestaurantsOnly() throws Exception {
        Staff ownStaff = staffManagementService.createStaffAccount(manager, res1, "", "");
        String username = ownStaff.getUserName();
        ownStaff.setPasswordHash(PasswordUtil.hash("custompass"));
        dataStore.updateUser(ownStaff);

        // Lock & unlock
        staffManagementService.setAccountLocked(manager, ownStaff, true);
        assertThrows(AuthenticationException.class, () -> dataStore.authenticate(username, "custompass"));
        staffManagementService.setAccountLocked(manager, ownStaff, false);
        assertSame(ownStaff, dataStore.authenticate(username, "custompass"));

        // Reset password back to 123456
        staffManagementService.resetPasswordToDefault(manager, ownStaff);
        assertSame(ownStaff, dataStore.authenticate(username, "123456"));

        // Cannot manage staff from another manager's restaurant
        Manager otherManager = new Manager("mgr_other", PasswordUtil.hash("123456"), "m2@mail.com", "0901112233");
        dataStore.registerUser(otherManager);
        Restaurant otherRes = new MenuService(dataStore).createRestaurant(otherManager, "Other Res", "99 Street");
        Staff otherStaff = staffManagementService.createStaffAccount(otherManager, otherRes, "", "");
        assertThrows(InvalidOperationException.class,
                () -> staffManagementService.setAccountLocked(manager, otherStaff, true));
        assertThrows(InvalidOperationException.class,
                () -> staffManagementService.deleteAccount(manager, manager));

        // Delete own staff
        staffManagementService.deleteAccount(manager, ownStaff);
        assertTrue(dataStore.findUserByUsername(username).isEmpty());
    }
}
