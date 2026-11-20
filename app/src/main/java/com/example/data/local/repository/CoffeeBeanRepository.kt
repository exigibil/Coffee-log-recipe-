package com.example.data.local.repository

import com.example.data.local.dao.CoffeeBeanDao
import com.example.data.local.entity.CoffeeBean
import kotlinx.coroutines.flow.Flow

class CoffeeBeanRepository(private val coffeeBeanDao: CoffeeBeanDao) {
    val allCoffeeBeans: Flow<List<CoffeeBean>> = coffeeBeanDao.getAllCoffeeBeans()

    fun searchCoffeeBeans(query: String): Flow<List<CoffeeBean>> =
        coffeeBeanDao.searchCoffeeBeans(query.trim())

    suspend fun getAllCoffeeBeansList(): List<CoffeeBean> =
        coffeeBeanDao.getAllCoffeeBeansList()

    suspend fun getById(id: Long): CoffeeBean? =
        coffeeBeanDao.getCoffeeBeanById(id)

    suspend fun insert(bean: CoffeeBean): Long =
        coffeeBeanDao.insertCoffeeBean(bean)

    suspend fun insertAll(beans: List<CoffeeBean>): List<Long> =
        coffeeBeanDao.insertCoffeeBeans(beans)

    suspend fun update(bean: CoffeeBean): Int =
        coffeeBeanDao.updateCoffeeBean(bean.copy(updatedAt = System.currentTimeMillis()))

    suspend fun delete(bean: CoffeeBean) =
        coffeeBeanDao.deleteCoffeeBean(bean)

    suspend fun deleteById(id: Long) =
        coffeeBeanDao.deleteCoffeeBeanById(id)
}
