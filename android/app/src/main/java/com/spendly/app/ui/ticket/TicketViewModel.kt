package com.spendly.app.ui.ticket

import android.content.Context
import android.net.Uri
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spendly.app.data.api.ApiClient
import com.spendly.app.data.api.TicketApi
import com.spendly.app.data.api.uriToMultipartBody
import com.spendly.app.data.model.TicketResponse
import kotlinx.coroutines.launch

class TicketViewModel : ViewModel() {

    private val ticketApi: TicketApi = ApiClient.retrofit.create(TicketApi::class.java)

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> get() = _isLoading

    private val _ticketResult = MutableLiveData<TicketResponse?>()
    val ticketResult: LiveData<TicketResponse?> get() = _ticketResult

    private val _errorMessage = MutableLiveData<String?>()
    val errorMessage: LiveData<String?> get() = _errorMessage

    fun uploadTicket(context: Context, imageUri: Uri) {
        val multipartBody = uriToMultipartBody(context, imageUri)
        if (multipartBody == null) {
            _errorMessage.value = "Impossible de lire le fichier image."
            return
        }

        _isLoading.value = true
        _errorMessage.value = null

        viewModelScope.launch {
            try {
                val response = ticketApi.uploadTicket(multipartBody)
                if (response.isSuccessful && response.body() != null) {
                    _ticketResult.value = response.body()
                } else {
                    _errorMessage.value = "Erreur serveur : ${response.code()}"
                }
            } catch (e: Exception) {
                _errorMessage.value = "Erreur réseau : ${e.localizedMessage}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun retryExtraction(ticketId: Long) {
        _isLoading.value = true
        viewModelScope.launch {
            try {
                val response = ticketApi.retryExtraction(ticketId)
                if (response.isSuccessful && response.body() != null) {
                    _ticketResult.value = response.body()
                } else {
                    _errorMessage.value = "Échec du retry : ${response.code()}"
                }
            } catch (e: Exception) {
                _errorMessage.value = "Erreur réseau : ${e.localizedMessage}"
            } finally {
                _isLoading.value = false
            }
        }
    }
}