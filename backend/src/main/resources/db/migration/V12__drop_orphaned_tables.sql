-- Drop orphaned tables related to Food & Beverage, Lockers, and Parking
-- These modules have been removed from the application scope

DROP TABLE IF EXISTS food_items;
DROP TABLE IF EXISTS food_stalls;
DROP TABLE IF EXISTS food_courts;

DROP TABLE IF EXISTS locker_transactions;
DROP TABLE IF EXISTS lockers;

DROP TABLE IF EXISTS parking_transactions;
DROP TABLE IF EXISTS parking_lots;
