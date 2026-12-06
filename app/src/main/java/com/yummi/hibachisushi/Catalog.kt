package com.yummi.hibachisushi

data class CatalogProduct(val category: String, val code: String, val name: String, val price: Double)

object YummiCatalog {
    val hibachiCategories = listOf("Entrees", "Combinations", "Yummi Special", "Kids Meals", "Side Orders", "Soba Noodles", "Appetizers", "Desserts", "Salads", "Beverages")
    val hibachi = listOf(
        CatalogProduct("Entrees","1","Sauteed Vegetables",11.48),
        CatalogProduct("Entrees","2","Teriyaki Chicken",12.45), CatalogProduct("Entrees","3","Hibachi Chicken",12.45),
        CatalogProduct("Entrees","4","Teriyaki Steak",13.60), CatalogProduct("Entrees","5","Hibachi Steak",13.60),
        CatalogProduct("Entrees","6","Hibachi Shrimp",14.00), CatalogProduct("Entrees","7","Teriyaki Shrimp",14.00),
        CatalogProduct("Entrees","8","Teriyaki Jumbo Shrimp",14.45), CatalogProduct("Entrees","9","Hibachi Jumbo Shrimp",14.45),
        CatalogProduct("Entrees","10","Teriyaki Scallops",18.20), CatalogProduct("Entrees","10","Hibachi Scallops",18.20),
        CatalogProduct("Entrees","11","Teriyaki Salmon",17.75), CatalogProduct("Entrees","12","Hibachi Salmon",17.75),
        CatalogProduct("Combinations","11","Steak and chicken",16.40), CatalogProduct("Combinations","12","Steak and shrimp",17.00),
        CatalogProduct("Combinations","13","Chicken and shrimp",16.80), CatalogProduct("Combinations","14","Steak and scallops",19.45),
        CatalogProduct("Combinations","15","Chicken and scallops",19.45), CatalogProduct("Combinations","16","Shrimp and scallops",20.20),
        CatalogProduct("Yummi Special","21","Shrimp, Chicken and Steak",20.70), CatalogProduct("Yummi Special","22","Shrimp, Chicken and Scallops",22.70),
        CatalogProduct("Yummi Special","23","Shrimp, Steak, Chicken and Scallops",23.60), CatalogProduct("Yummi Special","24","Steak, Chicken and Salmon",22.80),
        CatalogProduct("Yummi Special","25","Steak, Chicken and Scallops",22.75), CatalogProduct("Yummi Special","26","Seafood imperial dinner",24.60),
        CatalogProduct("Kids Meals","17","Chicken nuggets",8.45), CatalogProduct("Kids Meals","18","Kids Teriyaki Chicken",9.25),
        CatalogProduct("Kids Meals","19","Kids Hibachi Chicken",9.25), CatalogProduct("Kids Meals","20","Kids Teriyaki Steak",10.50),
        CatalogProduct("Kids Meals","21","Kids Hibachi Steak",10.50), CatalogProduct("Kids Meals","22","Kids Teriyaki Shrimp",11.00), CatalogProduct("Kids Meals","23","Kids Hibachi Shrimp",11.00),
        CatalogProduct("Side Orders","27","Side Teriyaki Scallops",12.65), CatalogProduct("Side Orders","27a","Side Hibachi Scallops",12.65),
        CatalogProduct("Side Orders","28","Side Teriyaki Salmon",13.00), CatalogProduct("Side Orders","28a","Side Hibachi Salmon",13.00),
        CatalogProduct("Side Orders","29","Slice carrots",4.45), CatalogProduct("Side Orders","30","Zucchini and onions",4.45),
        CatalogProduct("Side Orders","31","Sauteed Mushrooms",4.45), CatalogProduct("Side Orders","32","Sauteed Broccoli",4.45),
        CatalogProduct("Side Orders","33","Mixed Vegetables",7.75), CatalogProduct("Side Orders","34","Side Teriyaki Chicken",7.80),
        CatalogProduct("Side Orders","34a","Side Hibachi Chicken",7.80), CatalogProduct("Side Orders","35","Side Teriyaki Steak",8.75),
        CatalogProduct("Side Orders","35a","Side Hibachi Steak",8.75), CatalogProduct("Side Orders","36","Side Teriyaki Shrimp",10.95),
        CatalogProduct("Side Orders","36a","Side Hibachi Shrimp",10.95), CatalogProduct("Side Orders","37","Side Teriyaki Jumbo shrimp",12.99),
        CatalogProduct("Side Orders","37a","Side Hibachi Jumbo shrimp",12.99), CatalogProduct("Side Orders","38","Side Fried rice",4.45),
        CatalogProduct("Side Orders","38a","Side White rice",4.45), CatalogProduct("Side Orders","39","Individual sauces",1.50),
        CatalogProduct("Soba Noodles","40","Plain Noodles",5.00), CatalogProduct("Soba Noodles","41","Yaki Soba Noodles",11.50),
        CatalogProduct("Soba Noodles","42","Chicken Yaki Soba Noodles",12.50), CatalogProduct("Soba Noodles","43","Steak Yaki Soba Noodles",13.99),
        CatalogProduct("Soba Noodles","44","Shrimp Yaki Soba Noodles",14.99),
        CatalogProduct("Appetizers","45","Egg rolls",4.75), CatalogProduct("Appetizers","46","Fried Cheese Wonton",4.50),
        CatalogProduct("Appetizers","47","Spring roll",4.00), CatalogProduct("Appetizers","48","Fried chicken wings",12.99),
        CatalogProduct("Appetizers","48a","Plain Wings",9.00), CatalogProduct("Appetizers","49","Teriyaki wings",12.99),
        CatalogProduct("Appetizers","49a","Hot wings",12.99), CatalogProduct("Appetizers","49b","Lemon Pepper wings",12.99),
        CatalogProduct("Appetizers","49c","Yummi wings",12.99), CatalogProduct("Appetizers","49d","Mango Habanero wings",12.99),
        CatalogProduct("Appetizers","50","Edamame",5.00), CatalogProduct("Appetizers","51","Chicken Dumplings",5.75), CatalogProduct("Appetizers","51a","Pork Dumplings",5.75),
        CatalogProduct("Desserts","52","Cheese cake",5.25),
        CatalogProduct("Salads","54","House salad",5.75), CatalogProduct("Salads","55","Chicken salad",8.25),
        CatalogProduct("Salads","56","Steak salad",9.75), CatalogProduct("Salads","57","Shrimp salad",9.75),
        CatalogProduct("Beverages","","Hot Tea Pot",3.24), CatalogProduct("Beverages","","Coffee",2.25),
        CatalogProduct("Beverages","","Medium soft drink",2.25),
        CatalogProduct("Beverages","","Large soft drink",2.75),
        CatalogProduct("Beverages","","Water Bottle",2.00),
        CatalogProduct("Beverages","","Soda Bottle",2.45),
        CatalogProduct("Beverages","","Water cup 16 Oz. (To Go)",1.25),
        CatalogProduct("Beverages","","Water cup 32 Oz. (To Go)",1.55)
    )
    val sushi = listOf(
        "Special Deep Fry Roll" to 12.00, "Pink Lady Roll" to 12.00, "Dragon Roll" to 11.45, "Zebra Roll" to 12.00,
        "Crazy Roll" to 12.00, "California Roll" to 9.00, "Tekka Maki" to 8.95, "Kappa Maki" to 8.95,
        "Rainbow Roll" to 14.00, "Yumi Roll" to 12.00, "Alaskan Roll" to 9.00, "Eel Roll" to 9.00,
        "Spicy Tuna Roll" to 9.75, "Spicy Tuna Crunch Roll" to 9.75, "Philadelphia Roll" to 10.00, "Tempura Roll" to 10.00,
        "C Roll" to 9.50, "Moon Roll" to 10.00, "Spicy Shrimp Roll" to 9.75, "Spicy Salmon Roll" to 10.75,
        "Spicy Salmon Crunch Roll" to 9.75, "Crunchy Crab" to 9.75, "Carolina Roll" to 9.75, "Crunchy Roll" to 11.00
    ).mapIndexed { i, item -> CatalogProduct("Sushi", (i+1).toString(), item.first, item.second) }
}
