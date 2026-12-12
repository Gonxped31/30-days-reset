package com.thirtydayreset.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

/**
 * A factory that builds the view model with [create]: `viewModel(factory = vmFactory { PairViewModel(keys) })`.
 * [create] runs with the [CreationExtras], for view models that need `createSavedStateHandle()`.
 */
internal inline fun <reified VM : ViewModel> vmFactory(crossinline create: CreationExtras.() -> VM): ViewModelProvider.Factory =
    viewModelFactory { initializer { create() } }
